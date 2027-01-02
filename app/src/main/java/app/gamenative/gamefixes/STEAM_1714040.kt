package app.gamenative.gamefixes

import android.content.Context
import app.gamenative.data.GameSource
import com.winlator.container.Container
import com.winlator.core.envvars.EnvVars
import timber.log.Timber

/**
 * Super Auto Pets (Steam)
 *
 * MelonLoader's Cpp2IL runs on .NET 9/10 under Wine/FEX (ARM64EC). .NET 7+ turns on
 * write-xor-execute JIT double mapping by default; under FEX the executable mapping can run
 * stale translated code (CustomAttributeFormatException during LibCpp2IL init), so disable W^X.
 *
 * FEXCore ARM64EC can also deadlock when several new Wine threads start at the same time while
 * the loader lock is held (loader lock vs FEX code-invalidation mutex writer count). MelonLoader's
 * .NET 6 Il2CppInterop Pass90 starts one ThreadPool worker per CPU for Parallel.ForEach while it
 * writes the generated assemblies, which can stall at "Writing assemblies..." with no error.
 * The Super Auto Pets recipe replaces MelonLoader's Il2CppAssemblyGenerator.dll with a
 * source-built copy that sets GeneratorOptions.Parallel=false on FEX/ARM64EC containers, so
 * Pass90 writes the assemblies sequentially instead.
 *
 * Wine's desktop explorer also starts tabtip.exe for the virtual desktop. tabtip registers a UI
 * Automation focus handler and queries the focused game window's provider; when the mod's
 * UnityA11y/AccessKit provider answers that cross-process query under Proton, Wine's
 * UIAutomationCore/RPC code faults inside the game and the game dies before it can draw. tabtip
 * only has work when SteamDeck=1 (the Steam on-screen keyboard), so disable it for this game with
 * WINEDLLOVERRIDES=tabtip.exe=d. Wine's UIA and the mod's accessibility tree stay enabled.
 */
private const val TABTIP_OFF_OVERRIDE = "tabtip.exe=d"

val STEAM_Fix_1714040: KeyedGameFix = object : KeyedGameFix {
    override val gameSource = GameSource.STEAM
    override val gameId = "1714040"

    override fun apply(
        context: Context,
        gameId: String,
        installPath: String,
        installPathWindows: String,
        container: Container,
    ): Boolean = try {
        val envVars = EnvVars(container.envVars)
        var changed = false

        for ((name, value) in mapOf(
            "DOTNET_EnableWriteXorExecute" to "0",
        )) {
            if (!envVars.has(name)) {
                envVars.put(name, value)
                changed = true
            }
        }

        val currentOverrides = envVars.get("WINEDLLOVERRIDES")
        val mergedOverrides = ensureTabtipDisabled(currentOverrides)
        if (mergedOverrides != currentOverrides) {
            envVars.put("WINEDLLOVERRIDES", mergedOverrides)
            changed = true
        }

        if (changed) {
            container.envVars = envVars.toString()
            container.saveData()
            Timber.tag("GameFixes").i("Added Super Auto Pets launch env fixes for game $gameId")
        }
        true
    } catch (e: Exception) {
        Timber.tag("GameFixes").e(e, "Failed to add Super Auto Pets launch env fixes for game $gameId")
        false
    }
}

/**
 * Returns [overrides] with `tabtip.exe=d` added, keeping every other override. A tabtip entry
 * already set to `d` is left as it is; any other tabtip entry is replaced so tabtip stays off.
 */
internal fun ensureTabtipDisabled(overrides: String): String {
    val parts = overrides.trim().split(';').map { it.trim() }.filter { it.isNotEmpty() }
    var hasTabtip = false
    var tabtipDisabled = true
    for (part in parts) {
        val names = part.substringBefore('=').split(',', ' ', '\t').filter { it.isNotEmpty() }
        if (names.none { isTabtipOverride(it) }) continue
        hasTabtip = true
        val mode = part.substringAfter('=', "").replace(" ", "").lowercase()
        if (mode != "d") tabtipDisabled = false
    }
    if (hasTabtip && tabtipDisabled) return overrides

    val kept = parts.mapNotNull { part ->
        val names = part.substringBefore('=').split(',', ' ', '\t').filter { it.isNotEmpty() }
        val remaining = names.filterNot { isTabtipOverride(it) }
        if (remaining.size == names.size) {
            part
        } else if (remaining.isEmpty()) {
            null
        } else if (part.contains('=')) {
            remaining.joinToString(",") + part.substring(part.indexOf('='))
        } else {
            remaining.joinToString(",")
        }
    }
    return (kept + TABTIP_OFF_OVERRIDE).joinToString(";")
}

private fun isTabtipOverride(rawName: String): Boolean {
    val name = rawName.trim().lowercase().removePrefix("*").removeSuffix(".dll")
    return name == "tabtip" || name == "tabtip.exe"
}
