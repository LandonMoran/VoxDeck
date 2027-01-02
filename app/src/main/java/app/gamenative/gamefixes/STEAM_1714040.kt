package app.gamenative.gamefixes

import app.gamenative.data.GameSource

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
 * Reporting one processor makes the generator write assemblies sequentially and keeps the thread
 * pool from starting a burst of Wine threads.
 */
val STEAM_Fix_1714040: KeyedGameFix = KeyedWineEnvVarFix(
    gameSource = GameSource.STEAM,
    gameId = "1714040",
    envVarsToSet = mapOf(
        "DOTNET_EnableWriteXorExecute" to "0",
        "DOTNET_PROCESSOR_COUNT" to "1",
    ),
)
