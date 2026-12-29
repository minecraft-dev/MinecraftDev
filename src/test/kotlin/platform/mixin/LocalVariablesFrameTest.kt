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

package com.demonwav.mcdev.platform.mixin

import com.demonwav.mcdev.framework.EdtInterceptor
import com.demonwav.mcdev.platform.mixin.inspection.MixinAnnotationTargetInspection
import com.demonwav.mcdev.platform.mixin.util.LocalVariables
import com.demonwav.mcdev.platform.mixin.util.findClassNodeByPsiClass
import com.intellij.psi.JavaPsiFacade
import com.intellij.psi.search.GlobalSearchScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.objectweb.asm.tree.IincInsnNode

@ExtendWith(EdtInterceptor::class)
@DisplayName("Local variables across stack map frames test")
class LocalVariablesFrameTest : BaseMixinTest() {

    private fun doTest(method: String) {
        buildProject {
            dir("test") {
                java(
                    "LocalVariablesFrameMixin.java",
                    """
                    package test;

                    import com.demonwav.mcdev.mixintestdata.locals.LocalsTestData;
                    import com.llamalad7.mixinextras.expression.Definition;
                    import com.llamalad7.mixinextras.expression.Expression;
                    import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
                    import com.llamalad7.mixinextras.sugar.Local;
                    import org.spongepowered.asm.mixin.Mixin;
                    import org.spongepowered.asm.mixin.injection.At;

                    @Mixin(LocalsTestData.class)
                    class LocalVariablesFrameMixin {

                        @Definition(id = "z", local = @Local(type = int.class, name = "z"))
                        @Expression("z = z + @(1)")
                        @ModifyExpressionValue(method = "$method", at = @At("MIXINEXTRAS:EXPRESSION"))
                        private int modifyIncrement(int one) {
                            return one;
                        }
                    }
                    """,
                )
            }
        }

        fixture.enableInspections(MixinAnnotationTargetInspection::class)
        fixture.checkHighlighting(false, false, false)
    }

    @Test
    @DisplayName("No Locals Leave Scope")
    fun noLocalsLeaveScope() {
        doTest("noLocalsLeaveScope")
    }

    @Test
    @DisplayName("Local Leaves Scope Before Increment")
    fun localLeavesScopeBeforeIncrement() {
        doTest("localLeavesScopeBeforeIncrement")
    }

    @Test
    @DisplayName("Wide Local Leaves Scope Before Increment")
    fun wideLocalLeavesScopeBeforeIncrement() {
        doTest("wideLocalLeavesScopeBeforeIncrement")

        val psiClass = JavaPsiFacade.getInstance(project).findClass(
            "com.demonwav.mcdev.mixintestdata.locals.LocalsTestData",
            GlobalSearchScope.allScope(project),
        )!!
        val classNode = findClassNodeByPsiClass(psiClass, module)!!
        val method = classNode.methods.first { it.name == "wideLocalLeavesScopeBeforeIncrement" }
        val zIncrement = method.instructions.first { it is IincInsnNode && it.`var` == 3 }
        // Locals dropped by a frame are still reported at the instruction right after it, so look one further
        val locals = LocalVariables.getLocals(module, classNode, method, zIncrement.next)!!

        assertEquals(listOf("x", "z", null, null), locals.drop(2).map { it?.name })
    }
}
