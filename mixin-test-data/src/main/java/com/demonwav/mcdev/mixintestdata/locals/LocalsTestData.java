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

package com.demonwav.mcdev.mixintestdata.locals;

public class LocalsTestData {
    public void noLocalsLeaveScope(int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                System.out.println(x + z);
            }
        }
    }

    // The branch in the middle of text's scope puts it in a stack map frame, so the frame at z++ has to chop it.
    public void localLeavesScopeBeforeIncrement(int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                String text = String.valueOf(x + z);
                if (text.isEmpty()) {
                    System.out.println("empty");
                }
                if (text.length() > size) {
                    return;
                }
            }
        }
    }

    public void wideLocalLeavesScopeBeforeIncrement(int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                long product = (long) x * z;
                if (product == 0) {
                    System.out.println("zero");
                }
                if (product > size) {
                    return;
                }
            }
        }
    }
}
