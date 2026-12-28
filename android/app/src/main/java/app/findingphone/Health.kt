package app.findingphone

/** What is wrong, if anything, that stops the Mac from finding this phone. */
sealed interface Health {
    data object NotPaired : Health
    data object NeedsBluetoothPermission : Health
    data object BluetoothOff : Health
    /** Paired and allowed, but the finder service is not running (or has not reported yet). */
    data object NotRunning : Health
    data class Ready(val sinceMillis: Long) : Health

    companion object {
        fun evaluate(paired: Boolean, bluetoothPermission: Boolean, link: LinkState, readySince: Long?): Health = when {
            !paired -> NotPaired
            !bluetoothPermission -> NeedsBluetoothPermission
            link == LinkState.BLUETOOTH_OFF -> BluetoothOff
            link == LinkState.READY && readySince != null -> Ready(readySince)
            else -> NotRunning
        }
    }
}
