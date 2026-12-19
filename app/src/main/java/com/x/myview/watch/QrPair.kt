package com.x.myview.watch

/** What a watch's QR code can tell us: its Bluetooth address and/or a name to look for. */
class QrPairResult(val address: String?, val name: String?)

/**
 * Reads the text of a scanned QR code and pulls out a Bluetooth address (AA:BB:CC:DD:EE:FF, AA-BB-..., or 12 hex digits)
 * or a device name (name=..., device=..., or a short plain text). There is no single standard for watch QR codes, so
 * Flow only understands these common shapes.
 */
object QrPair {
    private val MAC = Regex("(?<![0-9A-Fa-f])([0-9A-Fa-f]{2}[:\\-]){5}[0-9A-Fa-f]{2}(?![0-9A-Fa-f])")
    private val HEX12 = Regex("(?<![0-9A-Fa-f])[0-9A-Fa-f]{12}(?![0-9A-Fa-f])")
    private val NAME = Regex("(?:name|device|dev|n)[=:]\\s*\"?([^&\\s\",}]{2,30})", RegexOption.IGNORE_CASE)

    fun parse(raw: String): QrPairResult {
        val text = raw.trim()
        var address: String? = MAC.find(text)?.value?.uppercase()?.replace('-', ':')
        if (address == null) {
            HEX12.find(text)?.value?.uppercase()?.let { h -> address = h.chunked(2).joinToString(":") }
        }
        var name: String? = NAME.find(text)?.groupValues?.getOrNull(1)
        if (name == null && address == null && text.length in 2..30 && !text.contains("://") && !text.contains('\n')) name = text
        return QrPairResult(address, name)
    }
}
