/*
 * Minecraft Development for IntelliJ
 *
 * https://mcdev.io/
 *
 * Copyright (C) 2025 minecraft-dev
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

package com.demonwav.mcdev.platform.bukkit.framework

import com.demonwav.mcdev.facet.MinecraftLibraryDetector
import com.demonwav.mcdev.platform.PlatformType
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.JarFileSystem
import com.intellij.openapi.vfs.readText
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import java.io.IOException

class ModernPaperLibraryDetector : MinecraftLibraryDetector {
    override val platformType = PlatformType.PAPER

    override fun isLibraryPresent(project: Project, scope: GlobalSearchScope): Boolean =
        FilenameIndex.getVirtualFilesByName("apiVersioning.json", scope).any { versionFile ->
            ProgressManager.checkCanceled()
            val jarRoot = JarFileSystem.getInstance().getRootByEntry(versionFile) ?: return@any false
            if (!jarRoot.name.endsWith(".jar") || versionFile.parent != jarRoot) {
                return@any false
            }

            val marker = jarRoot.findFileByRelativePath("io/papermc/paper/ServerBuildInfo.class") ?: return@any false
            if (marker.isDirectory || !scope.contains(marker)) {
                return@any false
            }

            try {
                Gson().fromJson(versionFile.readText(), Map::class.java)?.get("currentApiVersion") is String
            } catch (_: IOException) {
                false
            } catch (_: JsonParseException) {
                false
            }
        }
}
