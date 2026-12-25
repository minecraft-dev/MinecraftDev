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

package com.demonwav.mcdev.platform.mixin.reference

import com.demonwav.mcdev.asset.MCDevBundle
import com.demonwav.mcdev.platform.mixin.handlers.InjectorAnnotationHandler
import com.demonwav.mcdev.platform.mixin.handlers.MixinAnnotationHandler
import com.demonwav.mcdev.platform.mixin.util.ClassAndFieldNode
import com.demonwav.mcdev.platform.mixin.util.ClassAndMethodNode
import com.demonwav.mcdev.platform.mixin.util.MixinConstants.Annotations.DESC
import com.demonwav.mcdev.platform.mixin.util.canonicalName
import com.demonwav.mcdev.platform.mixin.util.findClassNodeByQualifiedName
import com.demonwav.mcdev.platform.mixin.util.findOrConstructSourceField
import com.demonwav.mcdev.platform.mixin.util.findSourceField
import com.demonwav.mcdev.platform.mixin.util.memberReference
import com.demonwav.mcdev.util.MemberReference
import com.demonwav.mcdev.util.findModule
import com.demonwav.mcdev.util.toResolveResults
import com.demonwav.mcdev.util.toTypedArray
import com.intellij.codeInsight.completion.JavaLookupElementBuilder
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.command.CommandProcessor
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.patterns.ElementPattern
import com.intellij.patterns.PsiJavaPatterns
import com.intellij.patterns.StandardPatterns
import com.intellij.psi.JavaPsiFacade
import com.intellij.psi.PsiAnnotation
import com.intellij.psi.PsiAnnotationMemberValue
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementFactory
import com.intellij.psi.PsiField
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiLiteral
import com.intellij.psi.ResolveResult
import com.intellij.psi.util.parentOfType
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode

object DescReference : AbstractMethodReference() {
    val ELEMENT_PATTERN: ElementPattern<PsiLiteral> =
        PsiJavaPatterns.psiLiteral(StandardPatterns.string()).insideAnnotationParam(
            StandardPatterns.string().equalTo(DESC),
        )

    override fun unresolvedMessage(name: String?) = MCDevBundle("reference.unresolved.desc_member", name)

    override fun isValidAnnotation(name: String, project: Project) = name == DESC

    override fun parseSelector(context: PsiElement): DescSelector? {
        val annotation = context.parentOfType<PsiAnnotation>() ?: return null // @Desc
        return DescSelectorParser.Util.descSelectorFromAnnotation(annotation)
    }

    override fun getTargets(context: PsiElement): Collection<ClassNode>? {
        return parseSelector(context)?.owners?.mapNotNull { internalName ->
            findClassNodeByQualifiedName(context.project, context.findModule(), internalName.replace('/', '.'))
        }
    }

    /**
     * Injectors can only target methods. Anywhere else, `@Desc` may describe the target of an `@At`, which can also be
     * a field.
     */
    private fun canTargetFields(context: PsiElement): Boolean {
        val parentAnnotation = context.parentOfType<PsiAnnotation>()?.parentOfType<PsiAnnotation>() ?: return true
        return MixinAnnotationHandler.forMixinAnnotation(parentAnnotation) !is InjectorAnnotationHandler
    }

    /**
     * Finds the field described by this `@Desc` for each target class, or null for the targets which don't have it.
     */
    private fun findFields(context: PsiElement): List<ClassAndFieldNode?> {
        val selector = parseSelector(context) ?: return emptyList()
        val module = context.findModule()
        return getTargets(context).orEmpty().map { target ->
            // The owner of a field instruction can be a subclass of the class declaring the field
            generateSequence(target) { clazz ->
                clazz.superName?.let {
                    findClassNodeByQualifiedName(context.project, module, it.replace('/', '.'))
                }
            }.firstNotNullOfOrNull { clazz ->
                clazz.fields?.firstOrNull { selector.matchField(target.name, it.name, it.desc) }
                    ?.let { ClassAndFieldNode(clazz, it) }
            }
        }
    }

    private fun findSourceFields(context: PsiElement, canDecompile: Boolean): Sequence<PsiField> {
        if (!canTargetFields(context)) {
            return emptySequence()
        }
        return findFields(context).asSequence().filterNotNull().mapNotNull { (clazz, field) ->
            field.findSourceField(clazz, context.project, context.resolveScope, canDecompile)
        }
    }

    override fun isUnresolved(context: PsiElement): Boolean {
        return super.isUnresolved(context) && (!canTargetFields(context) || findFields(context).any { it == null })
    }

    override fun resolveForNavigation(context: PsiElement): Array<PsiElement>? {
        val methods = super.resolveForNavigation(context) ?: return null
        return methods + findSourceFields(context, canDecompile = true).toTypedArray()
    }

    override fun resolveReference(context: PsiElement): Array<ResolveResult> {
        return super.resolveReference(context) + findSourceFields(context, canDecompile = false).toResolveResults()
    }

    override fun getSuggestions(context: PsiElement, targets: Collection<ClassNode>): Array<Any> {
        val result = mutableListOf<LookupElement>()

        val allMethods = targets.asSequence()
            .flatMap { target ->
                target.methods.asSequence().map { ClassAndMethodNode(target, it) }
            }
            .groupBy { it.method.memberReference }
            .asSequence()
            .filter { it.value.size >= targets.size }
            .map { it.value.first() }
            .toList()

        for (m in allMethods) {
            val builder = methodLookupBuilder(m, MemberReference(m.method.name), context)
            val desc = m.method.desc
            result.add(addCompletionInfo(builder, m.method.name, Type.getArgumentTypes(desc), Type.getReturnType(desc)))
        }

        if (canTargetFields(context)) {
            val allFields = targets.asSequence()
                .flatMap { target ->
                    target.fields.asSequence().map { ClassAndFieldNode(target, it) }
                }
                .groupBy { it.field.memberReference }
                .values
                .filter { it.size >= targets.size }
                .map { it.first() }

            for ((clazz, field) in allFields) {
                val sourceField = field.findOrConstructSourceField(
                    clazz,
                    context.project,
                    scope = context.resolveScope,
                    canDecompile = false,
                )
                val builder = JavaLookupElementBuilder.forField(sourceField, field.name, null)
                    .withPresentableText(field.name)
                result.add(addCompletionInfo(builder, field.name, emptyArray(), Type.getType(field.desc)))
            }
        }

        return result.toTypedArray()
    }

    private fun addCompletionInfo(
        builder: LookupElementBuilder,
        name: String,
        argTypes: Array<Type>,
        returnType: Type,
    ): LookupElementBuilder {
        return builder.withInsertHandler { insertionContext, _ ->
            insertionContext.laterRunnable =
                CompleteDescReference(insertionContext.editor, insertionContext.file, name, argTypes, returnType)
        }
    }

    private class CompleteDescReference(
        private val editor: Editor,
        private val file: PsiFile,
        private val name: String,
        private val argTypes: Array<Type>,
        private val returnType: Type,
    ) : Runnable {
        private fun PsiElementFactory.createAnnotationMemberValueFromText(
            text: String,
            context: PsiElement?,
        ): PsiAnnotationMemberValue {
            val annotation = this.createAnnotationFromText("@Foo($text)", context)
            return annotation.findDeclaredAttributeValue("value")!!
        }

        override fun run() {
            // Commit changes made by code completion
            PsiDocumentManager.getInstance(file.project).commitDocument(editor.document)

            // Run command to replace PsiElement
            CommandProcessor.getInstance().runUndoTransparentAction {
                runWriteAction {
                    val descAnnotation = file.findElementAt(editor.caretModel.offset)?.parentOfType<PsiAnnotation>()
                        ?: return@runWriteAction
                    val project = editor.project ?: return@runWriteAction
                    val elementFactory = JavaPsiFacade.getElementFactory(project)
                    descAnnotation.setDeclaredAttributeValue(
                        "value",
                        elementFactory.createExpressionFromText(
                            "\"${StringUtil.escapeStringCharacters(name)}\"",
                            descAnnotation,
                        ),
                    )
                    if (argTypes.isNotEmpty()) {
                        val argsText = if (argTypes.size == 1) {
                            "${argTypes[0].canonicalName}.class"
                        } else {
                            "{${
                            argTypes.joinToString(", ") { type ->
                                "${type.canonicalName}.class"
                            }
                            }}"
                        }
                        descAnnotation.setDeclaredAttributeValue(
                            "args",
                            elementFactory.createAnnotationMemberValueFromText(argsText, descAnnotation),
                        )
                    } else {
                        descAnnotation.setDeclaredAttributeValue("args", null)
                    }
                    if (returnType.sort != Type.VOID) {
                        descAnnotation.setDeclaredAttributeValue(
                            "ret",
                            elementFactory.createAnnotationMemberValueFromText(
                                "${returnType.canonicalName}.class",
                                descAnnotation,
                            ),
                        )
                    } else {
                        descAnnotation.setDeclaredAttributeValue("ret", null)
                    }
                }
            }
        }
    }
}
