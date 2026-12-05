package com.aguiluxo.mifarelab

import android.app.PendingIntent
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private var nfcAdapter: NfcAdapter? = null
    private lateinit var log: TextView
    private lateinit var scroll: ScrollView
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        if (nfcAdapter == null) {
            append("Este dispositivo no tiene NFC.")
        } else if (!nfcAdapter!!.isEnabled) {
            append("NFC está desactivado. Actívalo en ajustes.")
        } else {
            append("Listo. Acerca una tarjeta Mifare Classic al teléfono.")
        }
    }

    override fun onResume() {
        super.onResume()
        enableForegroundDispatch()
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun enableForegroundDispatch() {
        val adapter = nfcAdapter ?: return
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            flags
        )
        adapter.enableForegroundDispatch(this, pi, null, null)
    }

    private fun handleIntent(intent: Intent) {
        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        else
            @Suppress("DEPRECATION") intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)

        if (tag == null) return
        val mfc = MifareClassic.get(tag)
        if (mfc == null) {
            append("La tarjeta no es Mifare Classic (o el lector no la soporta).")
            return
        }

        append("\n--- Tarjeta detectada, volcando... NO la muevas ---")
        scope.launch {
            try {
                val dump = withContext(Dispatchers.IO) {
                    CardDumper.dump(mfc, tag.id)
                }
                val file = withContext(Dispatchers.IO) { DumpStore.save(this@MainActivity, dump) }
                reportDump(dump, file)
            } catch (e: Exception) {
                append("Error durante el volcado: ${e.message}")
                append("Si dice 'Tag was lost', mantén la tarjeta quieta y pegada.")
            }
        }
    }

    private fun reportDump(dump: CardDump, file: File) {
        val uid = KeyDictionary.bytesToHex(dump.uid)
        append("\nUID: $uid   Tipo: ${dump.sizeLabel}")
        val okSectors = dump.sectors.count { it.keyType != null }
        append("Sectores leídos: $okSectors / ${dump.sectorCount}")
        append("Guardado: ${file.name}")

        // Value-blocks
        val vbs = DumpAnalyzer.findValueBlocks(dump)
        if (vbs.isNotEmpty()) {
            append("\n[Value-blocks detectados] (candidatos a saldo/créditos):")
            for (v in vbs) append("  bloque ${v.blockIndex}: valor=${v.value} (addr=${v.address})")
        } else {
            append("\nNo se detectaron value-blocks en formato nativo.")
        }

        // Comparar con el volcado anterior de la MISMA tarjeta si existe
        val previous = DumpStore.list(this).map { DumpStore.load(it) }
            .filter { KeyDictionary.bytesToHex(it.uid) == uid }
            .sortedByDescending { it.timestamp }
        if (previous.size >= 2) {
            val newest = previous[0]
            val prior = previous[1]
            val diffs = DumpAnalyzer.diff(prior, newest)
            append("\n[Diff vs volcado anterior] ${diffs.size} bloque(s) cambiados:")
            for (d in diffs) {
                val tag = if (d.isTrailer) " (trailer)" else ""
                append("  bloque ${d.blockIndex}$tag  offsets ${d.changedByteOffsets}")
                append("    ANTES: ${DumpAnalyzer.hexDump(d.oldBytes)}")
                append("    AHORA: ${DumpAnalyzer.hexDump(d.newBytes)}")
            }

            // Contadores sobre todo el histórico de esta tarjeta
            val counters = DumpAnalyzer.findCounters(previous.reversed())
            if (counters.isNotEmpty()) {
                append("\n[Contadores monótonos detectados]:")
                for (c in counters) {
                    append("  bloque ${c.blockIndex} byte ${c.byteOffset}: ${c.direction}  serie=${c.series}")
                }
            }
        } else {
            append("\n(Vuelca la tarjeta otra vez tras usarla para activar el diff y la detección de contadores.)")
        }
    }

    private fun append(text: String) {
        runOnUiThread {
            log.append(text + "\n")
            scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    // UI mínima construida por código para no depender de layouts XML.
    private fun buildUi(): LinearLayout {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 48, 16, 0)
        }
        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        buttons.addView(Button(this).apply {
            text = "Compartir último"
            setOnClickListener { shareDumps(all = false) }
        }, lp)
        buttons.addView(Button(this).apply {
            text = "Compartir todos"
            setOnClickListener { shareDumps(all = true) }
        }, lp)
        root.addView(buttons)

        scroll = ScrollView(this)
        log = TextView(this).apply {
            setPadding(24, 48, 24, 48)
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
            text = "Mifare Lab\n==========\n"
        }
        scroll.addView(log)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun shareDumps(all: Boolean) {
        val files = DumpStore.list(this).let { if (all) it else it.take(1) }
        if (files.isEmpty()) {
            append("No hay volcados guardados.")
            return
        }
        val authority = "$packageName.fileprovider"
        val uris = ArrayList(files.map { FileProvider.getUriForFile(this, authority, it) })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.type = "application/json"
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(intent, "Compartir volcados"))
    }
}
