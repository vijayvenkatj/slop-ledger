package com.paperledger.core.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Automatic backup to a folder the user picked through the Storage Access Framework.
 * The folder permission is persisted at pick time, so every later write needs no UI and no
 * storage permission; the same folder always holds one fresh `paper-ledger-autobackup.json`
 * that "Restore backup" can read back.
 */
object AutoBackup {

    const val FILE_NAME = "paper-ledger-autobackup.json"

    /** Creates or replaces the backup file inside the chosen tree. Returns true on success. */
    fun write(context: Context, treeUri: Uri, content: String): Boolean = runCatching {
        val resolver = context.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val treeDoc = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeId)
        val docUri = findChild(context, treeUri, treeId)
            ?: DocumentsContract.createDocument(resolver, treeDoc, "application/json", FILE_NAME)
            ?: return false
        resolver.openOutputStream(docUri, "wt")?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: return false
        true
    }.getOrDefault(false)

    private fun findChild(context: Context, treeUri: Uri, treeId: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        var found: String? = null
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == FILE_NAME) {
                        found = cursor.getString(0)
                        break
                    }
                }
            }
        }
        val id = found ?: return null
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
    }
}
