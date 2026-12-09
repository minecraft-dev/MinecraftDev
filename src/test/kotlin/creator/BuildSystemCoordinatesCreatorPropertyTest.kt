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

package com.demonwav.mcdev.creator

import com.demonwav.mcdev.creator.custom.TemplateDescriptor
import com.demonwav.mcdev.creator.custom.model.BuildSystemCoordinates
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Build System Coordinates Creator Property Tests")
class BuildSystemCoordinatesCreatorPropertyTest : CreatorTemplateProcessorTestBase() {

    private val template =
        """
        {
          "version": ${TemplateDescriptor.LATEST_FORMAT_VERSION},
          "properties": [
            {
              "name": "BUILD_COORDS",
              "type": "build_system_coordinates"
            }
          ]
        }
        """.trimIndent()

    @Test
    @DisplayName("Artifact ID Derived From Project Name")
    fun artifactIdDerivedFromProjectName() {
        makeTemplate(template)

        val projectNameProperty = processor.context.property<String>("PROJECT_NAME")
        val buildCoordsProperty = processor.context.property<BuildSystemCoordinates>("BUILD_COORDS")

        projectNameProperty.graphProperty.set("My Cool Project")
        assertEquals("my-cool-project", buildCoordsProperty.get()?.artifactId)
    }

    @Test
    @DisplayName("Initial Artifact ID Is Sanitized")
    fun initialArtifactIdIsSanitized() {
        processor.context.property<String>("PROJECT_NAME").graphProperty.set("My Cool Project")

        // Setting up a template again, e.g. after switching platforms, must not reset the artifact ID to the raw name
        makeTemplate(template)

        val buildCoordsProperty = processor.context.property<BuildSystemCoordinates>("BUILD_COORDS")
        assertEquals("my-cool-project", buildCoordsProperty.get()?.artifactId)
    }
}
