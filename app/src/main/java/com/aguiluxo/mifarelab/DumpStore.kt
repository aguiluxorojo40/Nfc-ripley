package com.aguiluxo.mifarelab

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persiste volcados como JSON en el almacenamiento interno de la app.
 * Formato simple y legible para poder exportarlo luego.
 */
object DumpStore {

    private fun dir(ctx: Context): File =
        File(ctx.filesDir, "dumps").apply { if (!exists()) mkdirs() }

    fun save(ctx: Context, dump: CardDump): File {
        val obj = JSONObject()
        obj.put("uid", KeyDictionary.bytesToHex(dump.uid))
        obj.put("type", dump.sizeLabel)
        obj.put("sectorCount", dump.sectorCount)
        obj.put("timestamp", dump.timestamp)

        val sectorsArr = JSONArray()
        for (s in dump.sectors) {
            val so = JSONObject()
            so.put("sector", s.sector)
            so.put("firstBlock", s.firstBlock)
            so.put("keyType", s.keyType ?: "")
            so.put("key", s.key?.let { KeyDictionary.bytesToHex(it) } ?: "")
            val blocksArr = JSONArray()
            for (b in s.blocks) blocksArr.put(KeyDictionary.bytesToHex(b))
            so.put("blocks", blocksArr)
            sectorsArr.put(so)
        }
        obj.put("sectors", sectorsArr)

        val uidHex = KeyDictionary.bytesToHex(dump.uid)
        val file = File(dir(ctx), "${uidHex}_${dump.timestamp}.json")
        file.writeText(obj.toString(2))
        return file
    }

    fun list(ctx: Context): List<File> =
        dir(ctx).listFiles { f -> f.extension == "json" }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun load(file: File): CardDump {
        val obj = JSONObject(file.readText())
        val uid = KeyDictionary.hexToBytes(obj.getString("uid"))
        val type = obj.getString("type")
        val sectorCount = obj.getInt("sectorCount")
        val ts = obj.optLong("timestamp", file.lastModified())

        val sectors = ArrayList<SectorResult>()
        val sectorsArr = obj.getJSONArray("sectors")
        for (i in 0 until sectorsArr.length()) {
            val so = sectorsArr.getJSONObject(i)
            val blocksArr = so.getJSONArray("blocks")
            val blocks = ArrayList<ByteArray>()
            for (j in 0 until blocksArr.length()) {
                blocks.add(KeyDictionary.hexToBytes(blocksArr.getString(j)))
            }
            val keyStr = so.optString("key", "")
            sectors.add(
                SectorResult(
                    sector = so.getInt("sector"),
                    keyType = so.optString("keyType", "").ifEmpty { null },
                    key = if (keyStr.isEmpty()) null else KeyDictionary.hexToBytes(keyStr),
                    blocks = blocks,
                    firstBlock = so.getInt("firstBlock"),
                    blockCount = blocks.size
                )
            )
        }
        return CardDump(uid, type, type, sectorCount, sectors, ts)
    }
}
