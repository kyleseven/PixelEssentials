package me.kyleseven.pixelessentials.database.repositories

import me.kyleseven.pixelessentials.database.generated.tables.records.WarpsRecord
import me.kyleseven.pixelessentials.database.generated.tables.references.PLAYERS
import me.kyleseven.pixelessentials.database.generated.tables.references.WARPS
import me.kyleseven.pixelessentials.database.models.StoredLocation
import me.kyleseven.pixelessentials.database.models.Warp
import org.jooq.DSLContext
import java.util.*

/**
 * Stores warps. All warps are kept in memory, so reads are fast and safe from any thread.
 */
class WarpRepository(private val dsl: DSLContext) {
    // In creation order. Replaced on write so other threads can read it safely
    @Volatile
    private var warps: Map<String, Warp> = dsl.selectFrom(WARPS)
        .orderBy(WARPS.WARP_ID)
        .fetch { it.toWarp() }
        .associateBy { cacheKey(it.name) }

    fun getWarp(name: String): Warp? {
        return warps[cacheKey(name)]
    }

    fun upsertWarp(warp: Warp, creatorUUID: UUID) {
        val location = warp.location
        dsl.insertInto(WARPS)
            .set(WARPS.NAME, warp.name)
            .set(
                WARPS.PLAYER_ID,
                dsl.select(PLAYERS.PLAYER_ID)
                    .from(PLAYERS)
                    .where(PLAYERS.UUID.eq(creatorUUID.toString()))
            )
            .set(WARPS.X, location.x)
            .set(WARPS.Y, location.y)
            .set(WARPS.Z, location.z)
            .set(WARPS.PITCH, location.pitch)
            .set(WARPS.YAW, location.yaw)
            .set(WARPS.WORLD, location.world)
            .onConflict(WARPS.NAME)
            .doUpdate()
            .set(
                WARPS.PLAYER_ID,
                dsl.select(PLAYERS.PLAYER_ID)
                    .from(PLAYERS)
                    .where(PLAYERS.UUID.eq(creatorUUID.toString()))
            )
            .set(WARPS.X, location.x)
            .set(WARPS.Y, location.y)
            .set(WARPS.Z, location.z)
            .set(WARPS.PITCH, location.pitch)
            .set(WARPS.YAW, location.yaw)
            .set(WARPS.WORLD, location.world)
            .execute()

        // Keep the saved capitalization
        val key = cacheKey(warp.name)
        warps = warps + (key to warp.copy(name = warps[key]?.name ?: warp.name))
    }

    fun deleteWarp(name: String) {
        dsl.deleteFrom(WARPS)
            .where(WARPS.NAME.eq(name))
            .execute()

        warps = warps - cacheKey(name)
    }

    fun getWarps(): List<Warp> {
        return warps.values.toList()
    }

    /**
     * Ignore case the same way as the database column (NOCASE), which only does so for A-Z.
     */
    private fun cacheKey(name: String): String {
        return String(CharArray(name.length) { i -> if (name[i] in 'A'..'Z') name[i].lowercaseChar() else name[i] })
    }

    private fun WarpsRecord.toWarp(): Warp {
        return Warp(
            name = name,
            location = StoredLocation(
                x = x,
                y = y,
                z = z,
                pitch = pitch,
                yaw = yaw,
                world = world
            )
        )
    }
}