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

package com.demonwav.mcdev.platform.fabric.inspection

import com.demonwav.mcdev.facet.MinecraftFacet
import com.demonwav.mcdev.platform.fabric.FabricModuleType
import com.demonwav.mcdev.platform.forge.inspections.sideonly.Side
import com.demonwav.mcdev.platform.minecraft.fabricloom.FabricLoomData
import com.demonwav.mcdev.util.findModule
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.openapi.module.ModuleUtilCore
import com.intellij.psi.PsiClass
import com.intellij.psi.PsiElement
import java.io.File
import org.jetbrains.plugins.gradle.util.GradleUtil

class FabricSideAnnotator : Annotator {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is PsiClass) {
            return
        }

        val module = ModuleUtilCore.findModuleForPsiElement(element) ?: return

        val instance = MinecraftFacet.getInstance(module) ?: return

        if (!instance.isOfType(FabricModuleType)) {
            return
        }

        Util.check(element)
    }

    object Util {
        fun check(psiClass: PsiClass) {
            if (psiClass.getUserData(Side.KEY) != null) {
                return
            }

            getSideFromJar(psiClass)?.let { psiClass.putUserData(Side.KEY, it) }
        }

        private fun getSideFromJar(psiClass: PsiClass): Side? {
            val path = psiClass.containingFile?.virtualFile?.path ?: return null
            if (!path.contains("!/")) return null
            val jarName = path.substringBefore("!/").substringAfterLast('/').removeSuffix(".jar")

            val loomData = getLoomData(psiClass) ?: return null
            if (!loomData.splitMinecraftJar) return null

            val clientDecompiler = loomData.decompileTasks["client"]?.firstOrNull() ?: return null
            val clientJarName = File(clientDecompiler.sourcesPath).name.removeSuffix("-sources.jar")

            return if (jarName == clientJarName) Side.CLIENT else null
        }

        fun getLoomData(element: PsiElement): FabricLoomData? {
            val module = element.findModule() ?: return null
            return GradleUtil.findGradleModuleData(module)?.children
                ?.find { it.key == FabricLoomData.KEY }?.data as? FabricLoomData
        }
    }
}
