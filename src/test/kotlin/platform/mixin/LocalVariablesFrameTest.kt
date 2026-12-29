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
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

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
}
