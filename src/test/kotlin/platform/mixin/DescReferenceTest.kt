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
import com.intellij.psi.PsiField
import com.intellij.psi.PsiMember
import com.intellij.psi.PsiMethod
import com.intellij.psi.PsiPolyVariantReference
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(EdtInterceptor::class)
@DisplayName("@Desc Reference Tests")
class DescReferenceTest : BaseMixinTest() {

    private fun configureMixin(desc: String, injector: String) {
        buildProject {
            dir("test") {
                java(
                    "DescMixin.java",
                    """
                    package test;

                    import com.demonwav.mcdev.mixintestdata.descReference.MixedIn;
                    import org.spongepowered.asm.mixin.Mixin;
                    import org.spongepowered.asm.mixin.injection.At;
                    import org.spongepowered.asm.mixin.injection.Desc;
                    import org.spongepowered.asm.mixin.injection.Inject;

                    @Mixin(MixedIn.class)
                    $desc
                    class DescMixin {

                        $injector
                        private void handler() {
                        }
                    }
                    """,
                )
            }
        }
    }

    private fun atTarget(atValue: String, target: String) =
        """@Inject(method = "targetMethod", at = @At(value = "$atValue", target = $target))"""

    private fun doHighlightTest(desc: String, injector: String) {
        configureMixin(desc, injector)
        fixture.enableInspections(UnresolvedReferenceInspection::class)
        fixture.checkHighlighting(false, false, false)
    }

    private fun resolveAtCaret(): PsiMember {
        val reference = fixture.getReferenceAtCaretPositionWithAssertion() as PsiPolyVariantReference
        return assertInstanceOf(PsiMember::class.java, reference.multiResolve(false).single().element)
    }

    private fun doCompletionTest(before: String, lookupString: String, after: String) {
        configureMixin(before, "")
        val item = fixture.completeBasic()?.single { it.lookupString == lookupString }
        if (item != null) {
            fixture.lookup.currentItem = item
            fixture.finishLookup('\n')
        }
        val descText = fixture.file.text.lineSequence().single { it.trimStart().startsWith("@Desc") }.trim()
        assertEquals(after, descText)
    }

    @Test
    @DisplayName("Method")
    fun method() {
        doHighlightTest(
            """@Desc(id = "foo", value = "calledMethod", args = int.class, ret = String.class)""",
            atTarget("INVOKE", "\"@Desc(foo)\""),
        )
    }

    @Test
    @DisplayName("Primitive Field")
    fun primitiveField() {
        doHighlightTest(
            """@Desc(id = "foo", value = "intField", ret = int.class)""",
            atTarget("FIELD", "\"@Desc(foo)\""),
        )
    }

    @Test
    @DisplayName("Object Field")
    fun objectField() {
        doHighlightTest(
            """@Desc(id = "foo", value = "stringField", ret = String.class)""",
            atTarget("FIELD", "\"@Desc(foo)\""),
        )
    }

    @Test
    @DisplayName("Static Field")
    fun staticField() {
        doHighlightTest(
            """@Desc(id = "foo", value = "staticField", ret = int.class)""",
            atTarget("FIELD", "\"@Desc(foo)\""),
        )
    }

    @Test
    @DisplayName("Inherited Field")
    fun inheritedField() {
        doHighlightTest(
            """@Desc(id = "foo", value = "inheritedField", ret = int.class)""",
            atTarget("FIELD", "\"@Desc(foo)\""),
        )
    }

    @Test
    @DisplayName("Args Are Ignored For Fields")
    fun argsAreIgnoredForFields() {
        doHighlightTest(
            """@Desc(id = "foo", value = "intField", args = String.class, ret = int.class)""",
            atTarget("FIELD", "\"@Desc(foo)\""),
        )
    }

    @Test
    @DisplayName("Field With Wrong Type")
    fun fieldWithWrongType() {
        val value = """<error descr="Cannot resolve method or field 'intField'">"intField"</error>"""
        doHighlightTest(
            """@Desc(id = "foo", value = $value, ret = long.class)""",
            atTarget("FIELD", """<error descr="Cannot resolve target reference '@Desc(foo)'">"@Desc(foo)"</error>"""),
        )
    }

    @Test
    @DisplayName("Field As Injector Target")
    fun fieldAsInjectorTarget() {
        val value = """<error descr="Cannot resolve method or field 'intField'">"intField"</error>"""
        doHighlightTest("", """@Inject(target = @Desc(value = $value, ret = int.class), at = @At("HEAD"))""")
    }

    @Test
    @DisplayName("Resolve Field From @Desc")
    fun resolveFieldFromDesc() {
        configureMixin("""@Desc(id = "foo", value = "int<caret>Field", ret = int.class)""", "")
        assertEquals("intField", assertInstanceOf(PsiField::class.java, resolveAtCaret()).name)
    }

    @Test
    @DisplayName("Resolve Inherited Field From @Desc")
    fun resolveInheritedFieldFromDesc() {
        configureMixin("""@Desc(id = "foo", value = "inherited<caret>Field", ret = int.class)""", "")
        val field = assertInstanceOf(PsiField::class.java, resolveAtCaret())
        assertEquals("inheritedField", field.name)
        assertEquals("MixedInBase", field.containingClass?.name)
    }

    @Test
    @DisplayName("Resolve Field From @At Target")
    fun resolveFieldFromAtTarget() {
        configureMixin(
            """@Desc(id = "foo", value = "intField", ret = int.class)""",
            atTarget("FIELD", "\"@Desc(f<caret>oo)\""),
        )
        assertEquals("intField", assertInstanceOf(PsiField::class.java, resolveAtCaret()).name)
    }

    @Test
    @DisplayName("Resolve Method From @At Target")
    fun resolveMethodFromAtTarget() {
        configureMixin(
            """@Desc(id = "foo", value = "calledMethod", args = int.class, ret = String.class)""",
            atTarget("INVOKE", "\"@Desc(f<caret>oo)\""),
        )
        assertEquals("calledMethod", assertInstanceOf(PsiMethod::class.java, resolveAtCaret()).name)
    }

    @Test
    @DisplayName("Complete Field")
    fun completeField() {
        doCompletionTest("""@Desc("intF<caret>")""", "intField", """@Desc(value = "intField", ret = int.class)""")
    }

    @Test
    @DisplayName("Completing Field Removes Args")
    fun completingFieldRemovesArgs() {
        doCompletionTest(
            """@Desc(value = "intF<caret>", args = String.class)""",
            "intField",
            """@Desc(value = "intField", ret = int.class)""",
        )
    }

    @Test
    @DisplayName("Complete Method")
    fun completeMethod() {
        doCompletionTest(
            """@Desc("called<caret>")""",
            "calledMethod",
            """@Desc(value = "calledMethod", args = int.class, ret = String.class)""",
        )
    }
}
