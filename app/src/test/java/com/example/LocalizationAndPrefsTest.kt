package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.KuroDeckPreferences
import com.example.model.DspConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
class LocalizationAndPrefsTest {

    private fun parseStringsXml(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as org.w3c.dom.Element
            val name = el.getAttribute("name")
            if (name.isNotBlank()) {
                map[name] = el.textContent ?: ""
            }
        }
        return map
    }

    @Test
    fun `english and persian string resources have 100 percent key and placeholder parity`() {
        val enFile = listOf(
            File("src/main/res/values/strings.xml"),
            File("app/src/main/res/values/strings.xml")
        ).first { it.exists() }
        val faFile = listOf(
            File("src/main/res/values-fa/strings.xml"),
            File("app/src/main/res/values-fa/strings.xml")
        ).first { it.exists() }

        val en = parseStringsXml(enFile)
        val fa = parseStringsXml(faFile)

        val missingInFa = en.keys - fa.keys
        assertTrue("Keys missing in values-fa/strings.xml: $missingInFa", missingInFa.isEmpty())

        val placeholderRegex = Regex("%\\d+\\$[sd]|%[sd]")
        val mismatched = mutableListOf<String>()
        en.forEach { (key, enVal) ->
            val faVal = fa[key] ?: return@forEach
            val enTokens = placeholderRegex.findAll(enVal).map { it.value }.sorted().toList()
            val faTokens = placeholderRegex.findAll(faVal).map { it.value }.sorted().toList()
            if (enTokens != faTokens) {
                mismatched += "$key (EN=$enTokens, FA=$faTokens)"
            }
        }
        assertTrue("Format placeholder mismatches between EN and FA: $mismatched", mismatched.isEmpty())
    }

    @Test
    fun `subBassExciter and sideHighShelfDb persist in dspConfigFlow and startup snapshot`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val prefs = KuroDeckPreferences(context)

        val target = DspConfig(
            subBassExciter = 0.65f,
            sideHighShelfDb = 3.5f,
            tapeWarmth = 0.4f
        )
        prefs.saveDspConfig(target)

        val loadedFlow = prefs.dspConfigFlow.first()
        assertEquals(0.65f, loadedFlow.subBassExciter, 0.001f)
        assertEquals(3.5f, loadedFlow.sideHighShelfDb, 0.001f)
        assertEquals(0.4f, loadedFlow.tapeWarmth, 0.001f)

        val snapshot = prefs.loadStartupPreferencesSnapshot()
        assertEquals(0.65f, snapshot.dspConfig.subBassExciter, 0.001f)
        assertEquals(3.5f, snapshot.dspConfig.sideHighShelfDb, 0.001f)
        assertEquals(0.4f, snapshot.dspConfig.tapeWarmth, 0.001f)
    }
}
