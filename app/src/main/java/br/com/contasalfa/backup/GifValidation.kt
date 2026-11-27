package br.com.contasalfa.backup

internal fun validateGifBlocks(bytes: ByteArray) {
    require(bytes.size >= 14)
    require(String(bytes, 0, 6, Charsets.US_ASCII) in setOf("GIF87a", "GIF89a"))
    var position = 13
    var frames = 0
    fun skip(count: Int) {
        require(count <= bytes.size - position) { "GIF incompleto." }
        position += count
    }
    fun byte(): Int {
        skip(1)
        return bytes[position - 1].toInt() and 255
    }
    fun colorTable(flags: Int) {
        if (flags and 128 != 0) skip(3 * (2 shl (flags and 7)))
    }
    fun subBlocks() {
        var size = byte()
        while (size != 0) {
            skip(size)
            size = byte()
        }
    }
    colorTable(bytes[10].toInt())
    while (true) {
        when (byte()) {
            0x21 -> {
                byte()
                subBlocks()
            }
            0x2c -> {
                skip(8)
                colorTable(byte())
                require(byte() in 2..8)
                require(position < bytes.size && bytes[position].toInt() != 0)
                subBlocks()
                frames++
            }
            0x3b -> {
                require(frames > 0 && position == bytes.size)
                return
            }
            else -> error("Estrutura do GIF inválida.")
        }
    }
}
