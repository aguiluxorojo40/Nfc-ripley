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
        "8FD0A4F256E9",
        // --- resto: claves públicas muy extendidas (dominio público,
        // circulan en herramientas open source como MIFARE Classic Tool / mfoc) ---
        "000000000001",
        "279305A7A2BF",
        "DD0505CF9658",
        "A64598A77478",
        "A22AE129C013",
        "7F33625BC129",
        "8829DA9DAF76",
        "CB5ADFA85E9D",
        "0297927C0F77",
        "FC00018778F7",
        "3A42F33AF429",
        "F124C2578AD0",
        "484558414354",
        "414C41524D20",
        "3B7E4FD575AD",
        "2A2C13CC242A",
        "5C598C9C58B1",
        "AB7A976775B4",
        "0297927C0F77",
        "BD493A3962B6",
        "E00000000000",
        "A1A2A3A4A5A6",
        "D3F7D3F7D3F7",
        "C0C1C2C3C4C5",
        "010203040506",
        "123456789ABC",
        "6A1987C40A21",
        "A68AC0CF0241",
        "1234567890AB",
        "515B57505F5A"
    ).distinctBy { bytesToHex(hexToBytes(it)) }.map { hexToBytes(it) }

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
