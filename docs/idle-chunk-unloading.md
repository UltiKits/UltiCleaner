# Why UltiCleaner does not unload idle chunks

UltiCleaner 2.0.0 removed `/clean chunks`, the 30-second chunk-unload task, the `chunk.*` settings and
`PreChunkUnloadEvent`. The server already unloads idle chunks by itself, so the feature had nothing useful to do
(UltiKits/UltiCleaner#27). This page records what to check before bringing it back.

## Current measurement

Measured on 2026-12-23 on a fresh Paper 26.3 build 258 test server with UltiTools-API 7.8.0 and zero players online
throughout. A temporary plugin sampled `World#getLoadedChunks()` once per second for 1,300 ticks in the overworld,
the Nether and the End.

| Step | Loaded chunks in each world |
| --- | --- |
| First tick | 1 |
| One second after startup, until the test loaded chunks | 0 |
| 25 chunks force-loaded, plus one distant chunk held by a plugin ticket as a control | 106 (includes neighbours) |
| One second after the 25 were released | 25, consistent with the control and its neighbours; none of the 25 released chunks |

The control stayed loaded to the end, so the drop was not a blanket unload or a broken reading. A chunk loaded once
with `World#loadChunk` and then left alone was also unloaded by the server, between 580 and 600 ticks after loading.

**Conclusion:** in the cases measured, this build still unloads idle chunks itself, and there is no longer even a
resident spawn area with no players online (Paper 1.21.4 kept 49 chunks per world). In those cases there is nothing
for this feature to do. Chunks loaded for a real player who then leaves were not measured.

## Two findings a reimplementation must not rediscover

1. **`Chunk#unload(true)` can return `false` for a chunk that does unload.** On build 258 the call returned `false`;
   the chunk was still loaded immediately after the call and gone on the next tick, while an identically loaded
   chunk that was left alone stayed for hundreds of ticks. Paper 1.21.4 also returned `false`. Code such as
   `if (chunk.unload(true)) count++` unloads chunks and reports zero. Check `World#isChunkLoaded` on a later tick.
   All chunks in these tests were loaded through the plugin API; a chunk loaded for a player was not tested.
2. **Plugin chunk tickets are not the full ticket set.** On build 258, force-loaded chunks and a chunk loaded with
   `World#loadChunk` had no entry in `Chunk#getPluginChunkTickets()`. On Paper 1.21.4, none of the 147 resident
   spawn chunks had one either. Treating "no plugin ticket" as "idle" would unload chunks the server or an operator
   is deliberately keeping.

`World#isChunkInUse` does not help: on both versions it returned `true` for every loaded chunk tested, whether or not
anything needed it.
The removed feature relied on it and therefore never unloaded anything.

## When to bring it back

Reconsider only if a supported server leaves idle chunks loaded. To check, with zero players online when counting:

1. Count loaded chunks per world after startup, and compare with any spawn area that version keeps.
2. Force-load a group of chunks, release them, and count again. Hold one distant chunk with a plugin ticket as a
   control.
3. Have a real player load an area away from the control and leave, then count again.
4. If the released chunks or the player's chunks stay loaded well past 600 ticks, the server is no longer doing this job.

Then repeat both findings above on that build. Do not write a local approximation of the server's retention rules;
use a supported "does anything still need this chunk" API if one exists.
