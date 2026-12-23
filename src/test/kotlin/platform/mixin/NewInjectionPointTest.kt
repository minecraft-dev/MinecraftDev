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
import com.demonwav.mcdev.platform.mixin.inspection.reference.UnresolvedReferenceInspection
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(EdtInterceptor::class)
@DisplayName("NEW injection point test")
class NewInjectionPointTest : BaseMixinTest() {

    private fun doTest(atValue: String, target: String) {
        buildProject {
            dir("test") {
                java(
                    "NewInjectionPointMixin.java",
                    """
                    package test;

                    import com.demonwav.mcdev.mixintestdata.meExpression.MEExpressionTestData;
                    import org.spongepowered.asm.mixin.Mixin;
                    import org.spongepowered.asm.mixin.injection.At;
                    import org.spongepowered.asm.mixin.injection.Inject;

                    @Mixin(MEExpressionTestData.class)
                    class NewInjectionPointMixin {

                        @Inject(method = "complexFunction", at = @At(value = "$atValue", target = "$target"))
                        public void onNew() {
                        }
                    }
                    """,
                )
            }
        }

        fixture.enableInspections(UnresolvedReferenceInspection::class)
        fixture.checkHighlighting(false, false, false)
    }

    @Test
    @DisplayName("Descriptor Target")
    fun descriptorTarget() {
        doTest("NEW", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")
    }

    @Test
    @DisplayName("Descriptor Target With Specifier")
    fun descriptorTargetWithSpecifier() {
        doTest("NEW:ONE", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")
    }
}
