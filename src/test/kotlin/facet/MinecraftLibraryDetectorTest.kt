/*
 * Minecraft Development for IntelliJ
 *
 * https://mcdev.io/
 *
 * Copyright (C) 2026 minecraft-dev
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, version 3.0 only.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.demonwav.mcdev.facet

import com.demonwav.mcdev.framework.ProjectBuilderTest
import com.demonwav.mcdev.platform.PlatformType
import com.demonwav.mcdev.platform.adventure.framework.AdventureLibraryDetector
import com.demonwav.mcdev.platform.bukkit.framework.ModernPaperLibraryDetector
import com.demonwav.mcdev.platform.minecraft.framework.MinecraftLibraryDetector as MinecraftPlatformLibraryDetector
import com.demonwav.mcdev.platform.mixin.framework.MixinLibraryDetector
import com.demonwav.mcdev.platform.sponge.framework.SpongeLibraryDetector
import com.demonwav.mcdev.platform.velocity.framework.VelocityLibraryDetector
import com.intellij.openapi.application.runReadAction
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.roots.ModuleRootModificationUtil
import com.intellij.openapi.vfs.JarFileSystem
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.GlobalSearchScopes
import com.intellij.testFramework.runInEdtAndWait
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes

class MinecraftLibraryDetectorTest : ProjectBuilderTest() {

    @Test
    fun `maven detector validates path coordinates and version`() {
        val strictDetector = object : MavenMinecraftLibraryDetector(
            PlatformType.BUKKIT,
            "org.bukkit",
            "bukkit",
        ) {}
        val compatibleDetector = object : MavenMinecraftLibraryDetector(
            PlatformType.PAPER,
            "io.papermc.paper",
            "paper-api",
            strict = false,
        ) {}

        val strictMatch = createRoot(
            "strict-match",
            mapOf(
                "META-INF/maven/org.bukkit/bukkit/pom.properties" to
                    "groupId=org.bukkit\nartifactId=bukkit\nversion=1.0\n",
            ),
        )
        val wrongCoordinates = createRoot(
            "wrong-coordinates",
            mapOf(
                "META-INF/maven/org.bukkit/bukkit/pom.properties" to
                    "groupId=example\nartifactId=other\nversion=1.0\n",
            ),
        )
        val missingVersion = createRoot(
            "missing-version",
            mapOf(
                "META-INF/maven/org.bukkit/bukkit/pom.properties" to
                    "groupId=org.bukkit\nartifactId=bukkit\n",
            ),
        )
        val paperCompatible = createRoot(
            "paper-compatible",
            mapOf(
                "META-INF/maven/io.papermc.paper/paper-api/pom.properties" to
                    "groupId=legacy.paper\nartifactId=legacy-api\nversion=1.0\n",
            ),
        )

        assertTrue(detect(strictDetector, strictMatch))
        assertFalse(detect(strictDetector, wrongCoordinates))
        assertFalse(detect(strictDetector, missingVersion))
        assertTrue(detect(compatibleDetector, paperCompatible))
    }

    @Test
    fun `manifest and service detectors preserve their content rules`() {
        val adventure = createRoot(
            "adventure",
            mapOf(
                "META-INF/MANIFEST.MF" to
                    "Manifest-Version: 1.0\nAutomatic-Module-Name: net.kyori.adventure\n\n",
            ),
        )
        val spongeWithoutVersion = createRoot(
            "sponge-without-version",
            mapOf(
                "META-INF/MANIFEST.MF" to
                    "Manifest-Version: 1.0\nImplementation-Title: SpongeAPI\n\n",
            ),
        )
        val mixin = createRoot(
            "mixin",
            mapOf("META-INF/services/org.spongepowered.asm.service.IMixinService" to ""),
        )
        val velocity = createRoot(
            "velocity",
            mapOf(
                "META-INF/services/javax.annotation.processing.Processor" to
                    "com.example.OtherProcessor\ncom.velocitypowered.api.plugin.ap.PluginAnnotationProcessor\n",
            ),
        )
        val wrongVelocity = createRoot(
            "wrong-velocity",
            mapOf(
                "META-INF/services/javax.annotation.processing.Processor" to
                    "com.example.OtherProcessor\n",
            ),
        )

        assertTrue(detect(AdventureLibraryDetector(), adventure))
        assertFalse(detect(SpongeLibraryDetector(), spongeWithoutVersion))
        assertTrue(detect(MixinLibraryDetector(), mixin))
        assertTrue(detect(VelocityLibraryDetector(), velocity))
        assertFalse(detect(VelocityLibraryDetector(), wrongVelocity))
    }

    @Test
    fun `modern paper requires a marker class and valid version in the same jar`(@TempDir tempDir: Path) {
        val markerName = "io/papermc/paper/ServerBuildInfo"
        val marker = ClassWriter(0).apply {
            visit(Opcodes.V17, Opcodes.ACC_PUBLIC, markerName, null, "java/lang/Object", null)
            visitEnd()
        }.toByteArray()
        val classEntry = mapOf("$markerName.class" to marker)
        val versionEntry = mapOf("apiVersioning.json" to """{"currentApiVersion":"1.21"}""".toByteArray())
        val matchingJar = createJar(tempDir, "paper.jar", classEntry + versionEntry)
        val classOnly = createJar(tempDir, "class-only.jar", classEntry)
        val resourceOnly = createJar(tempDir, "resource-only.jar", versionEntry)
        val invalidVersion = createJar(
            tempDir,
            "invalid-version.jar",
            classEntry + ("apiVersioning.json" to """{"currentApiVersion":123}""".toByteArray()),
        )

        val detector = ModernPaperLibraryDetector()
        assertTrue(detect(detector, matchingJar))
        assertFalse(detect(detector, classOnly, resourceOnly))
        assertFalse(detect(detector, invalidVersion))
    }

    @Test
    fun `class detector cannot escape the supplied scope`() {
        val minecraft = createRoot(
            "minecraft",
            mapOf(
                "net/minecraft/server/MinecraftServer.java" to
                    "package net.minecraft.server; public class MinecraftServer {}",
            ),
        )
        val unrelated = createRoot(
            "unrelated",
            mapOf("example/Placeholder.java" to "package example; public class Placeholder {}"),
        )

        val detector = MinecraftPlatformLibraryDetector()
        assertTrue(detect(detector, minecraft))
        assertFalse(detect(detector, unrelated))
    }

    private fun createRoot(name: String, files: Map<String, String>): VirtualFile {
        var firstFile: VirtualFile? = null
        buildProject {
            for ((path, content) in files) {
                val extension = path.substring(path.lastIndexOf('.'))
                val file = file("$name/$path", content, extension, configure = false, allowAst = true)
                if (firstFile == null) {
                    firstFile = file
                }
            }
        }

        return generateSequence(firstFile) { it.parent }
            .first { it.name == name }
    }

    private fun createJar(directory: Path, name: String, entries: Map<String, ByteArray>): VirtualFile {
        val path = directory.resolve(name)
        JarOutputStream(Files.newOutputStream(path)).use { stream ->
            for ((entry, contents) in entries) {
                stream.putNextEntry(JarEntry(entry))
                stream.write(contents)
                stream.closeEntry()
            }
        }

        val localFile = checkNotNull(LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path))
        val root = checkNotNull(JarFileSystem.getInstance().getJarRootForLocalFile(localFile))
        runInEdtAndWait { ModuleRootModificationUtil.addModuleLibrary(module, root.url) }
        return root
    }

    private fun detect(detector: MinecraftLibraryDetector, vararg roots: VirtualFile): Boolean {
        DumbService.getInstance(project).waitForSmartMode()
        val scope = GlobalSearchScopes.directoriesScope(project, true, *roots)
        return runReadAction { detector.isLibraryPresent(project, scope) }
    }
}
