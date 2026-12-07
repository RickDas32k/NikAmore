package com.music.nikamp

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Jetpack Compose's `painterResource(R.drawable.*)` throws at runtime if pointed
 * at an XML `<bitmap>` wrapper instead of a `<vector>` XML or raster image.
 */
class ComposeDrawableSafetyTest {

    private fun projectDir(): File {
        val here = File(".").canonicalFile
        return if (File(here, "app/src/main").exists()) File(here, "app/src/main") else File(here, "src/main")
    }

    @Test
    fun composePainterResource_neverTargetsBitmapXmlDrawable() {
        val mainDir = projectDir()
        val drawableDir = File(mainDir, "res/drawable")
        val bitmapXmlNames = drawableDir
            .listFiles { file -> file.extension == "xml" }
            .orEmpty()
            .filter { file ->
                val text = file.readText()
                text.contains("<bitmap") && !text.contains("<vector")
            }
            .mapTo(mutableSetOf()) { it.nameWithoutExtension }

        assertTrue("Expected at least one drawable directory", drawableDir.isDirectory)

        val violations = mutableListOf<String>()
        val callPattern = Regex("""painterResource\(\s*R\.drawable\.(\w+)\s*\)""")
        File(mainDir, "java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { ktFile ->
                val lines = ktFile.readLines()
                lines.forEachIndexed { idx, line ->
                    callPattern.findAll(line).forEach { match ->
                        val name = match.groupValues[1]
                        if (name in bitmapXmlNames) {
                            violations += "${ktFile.name}:${idx + 1} uses painterResource(R.drawable.$name)"
                        }
                    }
                }
            }

        assertTrue(
            "Compose painterResource must reference raster assets or <vector> XMLs, not <bitmap> XMLs: $violations",
            violations.isEmpty(),
        )
    }
}
