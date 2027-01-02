package app.gamenative.utils

import app.gamenative.PrefManager
import com.winlator.container.Container
import com.winlator.core.DefaultVersion
import com.winlator.core.KeyValueSet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContainerCreationDxvkDefaultTest {
    private lateinit var originalDxvk: String
    private lateinit var originalAsync: String
    private lateinit var originalAsyncCache: String
    private lateinit var originalVkd3d: String

    @Before
    fun setUp() {
        originalDxvk = DefaultVersion.DXVK
        originalAsync = DefaultVersion.ASYNC
        originalAsyncCache = DefaultVersion.ASYNC_CACHE
        originalVkd3d = DefaultVersion.VKD3D
    }

    @After
    fun tearDown() {
        DefaultVersion.DXVK = originalDxvk
        DefaultVersion.ASYNC = originalAsync
        DefaultVersion.ASYNC_CACHE = originalAsyncCache
        DefaultVersion.VKD3D = originalVkd3d
    }

    @Test
    fun `mali new container ignores PrefManager dxvk pick and uses async 1_10_3`() {
        setGpuDefaults(dxvk = "async-1.10.3", asyncCache = "0")
        installFakePrefManager(FakeDataStore()).use {
            PrefManager.dxWrapper = "dxvk-3.2.1-gn2-1"
            PrefManager.dxWrapperConfig =
                "version=3.2.1-gn2-1,framerate=0,maxDeviceMemory=0,async=1,asyncCache=1,vkd3dVersion=3.2-0"
            awaitUntil {
                PrefManager.dxWrapper == "dxvk-3.2.1-gn2-1" &&
                    PrefManager.dxWrapperConfig.startsWith("version=3.2.1-gn2-1")
            }

            val (wrapper, config) = ContainerUtils.defaultDxvkForNewContainer()

            assertEquals(Container.DEFAULT_DXWRAPPER, wrapper)
            val kvs = KeyValueSet(config)
            assertEquals("async-1.10.3", kvs.get("version"))
            assertEquals("1", kvs.get("async"))
            assertEquals("0", kvs.get("asyncCache"))
            assertEquals("2.14.1", kvs.get("vkd3dVersion"))
            // Keep the rest of the default DXVK config template.
            assertEquals("0", kvs.get("framerate"))
            assertEquals("gl", kvs.get("renderer"))
            assertEquals("12_1", kvs.get("vkd3dLevel"))
            // The stored preference is left as it is; only the new container's value changes.
            assertEquals("dxvk-3.2.1-gn2-1", PrefManager.dxWrapper)
            assertTrue(PrefManager.dxWrapperConfig.startsWith("version=3.2.1-gn2-1"))
        }
    }

    @Test
    fun `turnip new container uses the GPU default dxvk config not the PrefManager pick`() {
        setGpuDefaults(dxvk = "2.4.1-gplasync", asyncCache = "1")
        installFakePrefManager(FakeDataStore()).use {
            PrefManager.dxWrapper = "dxvk-3.2.1-gn2-1"
            PrefManager.dxWrapperConfig = "version=3.2.1-gn2-1,async=1,asyncCache=0"
            awaitUntil { PrefManager.dxWrapperConfig.startsWith("version=3.2.1-gn2-1") }

            val (wrapper, config) = ContainerUtils.defaultDxvkForNewContainer()

            assertEquals(Container.DEFAULT_DXWRAPPER, wrapper)
            val kvs = KeyValueSet(config)
            assertEquals("2.4.1-gplasync", kvs.get("version"))
            assertEquals("1", kvs.get("async"))
            assertEquals("1", kvs.get("asyncCache"))
        }
    }

    private fun setGpuDefaults(dxvk: String, asyncCache: String) {
        DefaultVersion.DXVK = dxvk
        DefaultVersion.ASYNC = "1"
        DefaultVersion.ASYNC_CACHE = asyncCache
        DefaultVersion.VKD3D = "2.14.1"
    }
}
