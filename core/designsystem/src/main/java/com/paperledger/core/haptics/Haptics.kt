package com.paperledger.core.haptics

class HapticsController {
    @Volatile
    var userEnabled: Boolean = true
}

interface Haptics {
    fun tick()

    fun key()

    fun select()

    fun step()

    fun confirm()

    fun reject()

    fun toggle(on: Boolean)

    fun threshold()

    fun handle()

    fun settle()

    fun longPress()
}
