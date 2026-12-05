package com.aguiluxo.mifarelab

/**
 * Herramientas de análisis / ingeniería inversa sobre volcados.
 */

data class BlockDiff(
    val sector: Int,
    val blockIndex: Int,      // índice absoluto de bloque
    val isTrailer: Boolean,
    val oldBytes: ByteArray,
    val newBytes: ByteArray,
    val changedByteOffsets: List<Int>
)

data class ValueBlockCandidate(
    val blockIndex: Int,
    val value: Int,           // valor little-endian interpretado
    val address: Int          // byte de dirección del value block
)

data class CounterCandidate(
    val blockIndex: Int,
    val byteOffset: Int,
    val series: List<Long>,   // valores observados a lo largo de los volcados
    val monotonic: Boolean,
    val direction: String     // "asciende", "desciende"
)

object DumpAnalyzer {

    /** Diff entre dos volcados: devuelve sólo los bloques que cambiaron. */
    fun diff(a: CardDump, b: CardDump): List<BlockDiff> {
        val result = ArrayList<BlockDiff>()
        val sectorsA = a.sectors.associateBy { it.sector }
        val sectorsB = b.sectors.associateBy { it.sector }

        for (sectorNum in sectorsA.keys.intersect(sectorsB.keys).sorted()) {
            val sa = sectorsA[sectorNum]!!
            val sb = sectorsB[sectorNum]!!
            val n = minOf(sa.blocks.size, sb.blocks.size)
            for (i in 0 until n) {
                val oldB = sa.blocks[i]
                val newB = sb.blocks[i]
                if (!oldB.contentEquals(newB)) {
                    val changed = ArrayList<Int>()
                    for (j in 0 until minOf(oldB.size, newB.size)) {
                        if (oldB[j] != newB[j]) changed.add(j)
                    }
                    val isTrailer = (i == sa.blocks.size - 1)
                    result.add(
                        BlockDiff(
                            sector = sectorNum,
                            blockIndex = sa.firstBlock + i,
                            isTrailer = isTrailer,
                            oldBytes = oldB,
                            newBytes = newB,
                            changedByteOffsets = changed
                        )
                    )
                }
            }
        }
        return result
    }

    /**
     * Detecta value-blocks en formato Mifare nativo:
     * bytes 0-3 = valor (LE), 4-7 = complemento del valor, 8-11 = valor otra vez,
     * 12 = addr, 13 = ~addr, 14 = addr, 15 = ~addr.
     */
    fun findValueBlocks(dump: CardDump): List<ValueBlockCandidate> {
        val out = ArrayList<ValueBlockCandidate>()
        for (s in dump.sectors) {
            for ((i, block) in s.blocks.withIndex()) {
                if (block.size != 16) continue
                if (i == s.blocks.size - 1) continue // saltar trailer
                if (isValueBlock(block)) {
                    val value = leInt(block, 0)
                    out.add(
                        ValueBlockCandidate(
                            blockIndex = s.firstBlock + i,
                            value = value,
                            address = block[12].toInt() and 0xFF
                        )
                    )
                }
            }
        }
        return out
    }

    private fun isValueBlock(b: ByteArray): Boolean {
        val v = leInt(b, 0)
        val vInv = leInt(b, 4)
        val v2 = leInt(b, 8)
        if (v != v2) return false
        if (v != vInv.inv()) return false
        val a = b[12].toInt() and 0xFF
        val aInv = b[13].toInt() and 0xFF
        val a2 = b[14].toInt() and 0xFF
        val aInv2 = b[15].toInt() and 0xFF
        if (a != a2 || aInv != aInv2) return false
        if (a != (aInv.inv() and 0xFF)) return false
        return true
    }

    /**
     * Detecta contadores: a lo largo de N volcados (>=3 recomendado),
     * busca offsets de byte cuyo valor cambia de forma monótona.
     * Analiza bytes sueltos y también enteros LE de 2 bytes.
     */
    fun findCounters(dumps: List<CardDump>): List<CounterCandidate> {
        if (dumps.size < 2) return emptyList()
        val out = ArrayList<CounterCandidate>()

        val base = dumps.first()
        for (s in base.sectors) {
            val sectorSeries = dumps.map { d -> d.sectors.firstOrNull { it.sector == s.sector } }
            if (sectorSeries.any { it == null }) continue

            val blockCount = s.blocks.size
            for (bi in 0 until blockCount) {
                if (bi == blockCount - 1) continue // trailer
                // bytes individuales
                for (off in 0 until 16) {
                    val series = sectorSeries.map { sr ->
                        (sr!!.blocks.getOrNull(bi)?.getOrNull(off)?.toLong()?.and(0xFF)) ?: -1L
                    }
                    if (series.any { it < 0 }) continue
                    if (series.distinct().size < 2) continue // no cambia
                    val dir = monotonicDir(series)
                    if (dir != null) {
                        out.add(
                            CounterCandidate(
                                blockIndex = s.firstBlock + bi,
                                byteOffset = off,
                                series = series,
                                monotonic = true,
                                direction = dir
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    private fun monotonicDir(series: List<Long>): String? {
        var asc = true
        var desc = true
        for (i in 1 until series.size) {
            if (series[i] < series[i - 1]) asc = false
            if (series[i] > series[i - 1]) desc = false
        }
        return when {
            asc && !desc -> "asciende"
            desc && !asc -> "desciende"
            else -> null
        }
    }

    private fun leInt(b: ByteArray, off: Int): Int {
        return (b[off].toInt() and 0xFF) or
                ((b[off + 1].toInt() and 0xFF) shl 8) or
                ((b[off + 2].toInt() and 0xFF) shl 16) or
                ((b[off + 3].toInt() and 0xFF) shl 24)
    }

    /** Formatea un bloque en hex + ASCII, estilo hexdump. */
    fun hexDump(b: ByteArray): String {
        val hex = b.joinToString(" ") { "%02X".format(it) }
        val ascii = b.map { c ->
            val v = c.toInt() and 0xFF
            if (v in 0x20..0x7E) v.toChar() else '.'
        }.joinToString("")
        return "$hex  |$ascii|"
    }
}
