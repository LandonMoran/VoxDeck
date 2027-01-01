package app.gamenative.gamefixes

import app.gamenative.data.GameSource

/**
 * Super Auto Pets (Steam)
 *
 * MelonLoader's Cpp2IL runs on .NET 9/10 under Wine/FEX (ARM64EC). .NET 7+ turns on
 * write-xor-execute JIT double mapping by default; under FEX the executable mapping can run
 * stale translated code (CustomAttributeFormatException during LibCpp2IL init), so disable W^X.
 */
val STEAM_Fix_1714040: KeyedGameFix = KeyedWineEnvVarFix(
    gameSource = GameSource.STEAM,
    gameId = "1714040",
    envVarsToSet = mapOf(
        "DOTNET_EnableWriteXorExecute" to "0",
    ),
)
