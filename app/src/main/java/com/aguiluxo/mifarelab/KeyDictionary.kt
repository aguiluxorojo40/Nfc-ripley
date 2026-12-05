package com.aguiluxo.mifarelab

/**
 * Diccionario de claves conocidas para Mifare Classic.
 * Las primeras son las universales (fábrica / clones genéricos); el resto son
 * claves de dominio público muy extendidas. Puedes añadir las tuyas.
 *
 * Nota legal: este diccionario sólo contiene claves de dominio público / de fábrica.
 * No incluye claves propietarias de ningún operador.
 */
object KeyDictionary {

    val KEYS: List<ByteArray> = listOf(
        "FFFFFFFFFFFF", // clave por defecto de fábrica (la más común en clones)
        "000000000000", // todo ceros
        "A0A1A2A3A4A5", // MAD key A (público, NXP app note)
        "D3F7D3F7D3F7", // NDEF key A (público)
        "B0B1B2B3B4B5",
        "4D3A99C351DD",
        "1A982C7E459A",
        "AABBCCDDEEFF",
        "714C5C886E97",
        "587EE5F9350F",
        "A0478CC39091",
        "533CB6C723F6",
        "8FD0A4F256E9"
    ).map { hexToBytes(it) }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "")
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            out[i] = ((Character.digit(clean[i * 2], 16) shl 4) +
                    Character.digit(clean[i * 2 + 1], 16)).toByte()
        }
        return out
    }

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02X".format(it) }
}
