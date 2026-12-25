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

package com.demonwav.mcdev.mixintestdata.descReference;

public class MixedIn extends MixedInBase {
    private static int staticField;

    private int intField;
    private String stringField;

    public void targetMethod() {
        this.intField = 1;
        this.stringField = "Hello";
        this.inheritedField = 2;
        staticField = 3;
        this.calledMethod(this.intField);
    }

    private String calledMethod(int arg) {
        return this.stringField;
    }
}
