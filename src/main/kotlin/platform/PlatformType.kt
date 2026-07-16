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

package com.demonwav.mcdev.platform

import com.demonwav.mcdev.platform.adventure.AdventureModuleType
import com.demonwav.mcdev.platform.architectury.ArchitecturyModuleType
import com.demonwav.mcdev.platform.bukkit.BukkitModuleType
import com.demonwav.mcdev.platform.bukkit.PaperModuleType
import com.demonwav.mcdev.platform.bukkit.SpigotModuleType
import com.demonwav.mcdev.platform.bungeecord.BungeeCordModuleType
import com.demonwav.mcdev.platform.bungeecord.WaterfallModuleType
import com.demonwav.mcdev.platform.fabric.FabricModuleType
import com.demonwav.mcdev.platform.forge.ForgeModuleType
import com.demonwav.mcdev.platform.minecraft.MinecraftModuleType
import com.demonwav.mcdev.platform.mixin.MixinModuleType
import com.demonwav.mcdev.platform.neoforge.NeoForgeModuleType
import com.demonwav.mcdev.platform.sponge.SpongeModuleType
import com.demonwav.mcdev.platform.velocity.VelocityModuleType

enum class PlatformType(
    val type: AbstractModuleType<*>,
    private val parent: PlatformType? = null,
) {

    BUKKIT(BukkitModuleType),
    SPIGOT(SpigotModuleType, BUKKIT),
    PAPER(PaperModuleType, SPIGOT),
    ARCHITECTURY(ArchitecturyModuleType),
    FORGE(ForgeModuleType),
    FABRIC(FabricModuleType),
    SPONGE(SpongeModuleType),
    BUNGEECORD(BungeeCordModuleType),
    WATERFALL(WaterfallModuleType, BUNGEECORD),
    VELOCITY(VelocityModuleType),
    MIXIN(MixinModuleType),
    NEOFORGE(NeoForgeModuleType),
    MINECRAFT(MinecraftModuleType),
    ADVENTURE(AdventureModuleType),
    ;

    private val children = mutableListOf<PlatformType>()

    init {
        parent?.addChild(this)
    }

    private fun addChild(child: PlatformType) {
        children += child
        parent?.addChild(child)
    }

    companion object {
        fun removeParents(types: Set<PlatformType?>) =
            types.asSequence()
                .filterNotNull()
                .filter { type -> type.children.isEmpty() || types.none { type.children.contains(it) } }
                .toHashSet()
    }
}
