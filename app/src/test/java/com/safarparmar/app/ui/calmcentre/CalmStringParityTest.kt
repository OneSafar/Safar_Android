package com.safarparmar.app.ui.calmcentre

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every Calm Centre string must exist in English, Hindi and Hinglish, with the same format args. */
class CalmStringParityTest {
    private fun res(dir: String): Map<String, String> {
        val file = listOf(File("src/main/res/$dir/calm_strings.xml"), File("app/src/main/res/$dir/calm_strings.xml")).first { it.exists() }
        return Regex("""<(?:string|plurals) name="([^"]+)">([\s\S]*?)</(?:string|plurals)>""").findAll(file.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test fun allThreeLocalesHaveTheSameKeysAndPlaceholders() {
        val en = res("values")
        assertTrue(en.size > 100)
        listOf("values-hi", "values-b+hi+Latn").forEach { dir ->
            val other = res(dir)
            assertEquals(dir, en.keys, other.keys)
            en.forEach { (key, value) ->
                val args = Regex("""%\d\$[ds]""").findAll(value).map { it.value }.toSet()
                assertEquals("$dir/$key", args, Regex("""%\d\$[ds]""").findAll(other.getValue(key)).map { it.value }.toSet())
            }
        }
    }
}
