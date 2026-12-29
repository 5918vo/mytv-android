package top.yogiczy.mytv.core.data.repositories.vod

import android.content.Context
import android.os.Build
import dalvik.system.DexClassLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.core.data.entities.vod.VodSite
import top.yogiczy.mytv.core.data.network.DohDns
import top.yogiczy.mytv.core.data.utils.Logger
import java.io.File
import java.io.IOException
import java.lang.reflect.Method
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * TVBox / CatVod `type=3` JAR 爬虫动态加载器。
 *
 * 兼容标准 `com.github.catvod.spider.<Name>` 类与 `Init.init(Context)`，
 * 支持 `<url>;md5;<hex>` 校验与常见的图片头伪装（自动定位 `PK\x03\x04` ZIP 起始偏移）。
 */
object SpiderLoader {
    private const val TVBOX_USER_AGENT = "okhttp/3.12.11"
    private const val SPIDER_PKG = "com.github.catvod.spider."

    private val log = Logger.create(SpiderLoader::class.java.simpleName)

    @Volatile
    private var appContext: Context? = null

    private val jarMutex = Mutex()
    private val classLoaders = ConcurrentHashMap<String, DexClassLoader>()
    private val spiderCache = ConcurrentHashMap<String, Any>()

    private val httpClient = OkHttpClient.Builder()
        .dns(DohDns)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun clearInstances() {
        spiderCache.clear()
    }

    suspend fun homeContent(site: VodSite, filter: Boolean = true): String =
        withContext(Dispatchers.IO) {
            val spider = getOrCreateSpider(site)
            val method = findMethod(spider.javaClass, "homeContent", Boolean::class.javaPrimitiveType)
                ?: throw IOException("爬虫不支持 homeContent: ${site.api}")
            invokeSpiderString(method, spider, filter)
        }

    suspend fun homeVideoContent(site: VodSite): String =
        withContext(Dispatchers.IO) {
            val spider = getOrCreateSpider(site)
            val method = findMethod(spider.javaClass, "homeVideoContent") ?: return@withContext ""
            invokeSpiderString(method, spider)
        }

    suspend fun categoryContent(
        site: VodSite,
        tid: String,
        pg: String,
        filter: Boolean = false,
        extend: HashMap<String, String> = HashMap(),
    ): String = withContext(Dispatchers.IO) {
        val spider = getOrCreateSpider(site)
        val method = findMethod(
            spider.javaClass,
            "categoryContent",
            String::class.java,
            String::class.java,
            Boolean::class.javaPrimitiveType,
            HashMap::class.java,
        ) ?: throw IOException("爬虫不支持 categoryContent: ${site.api}")
        invokeSpiderString(method, spider, tid, pg, filter, extend)
    }

    suspend fun detailContent(site: VodSite, vodId: String): String =
        withContext(Dispatchers.IO) {
            val spider = getOrCreateSpider(site)
            val method = findMethod(spider.javaClass, "detailContent", List::class.java)
                ?: throw IOException("爬虫不支持 detailContent: ${site.api}")
            invokeSpiderString(method, spider, ArrayList(listOf(vodId)))
        }

    suspend fun searchContent(site: VodSite, keyword: String, quick: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val spider = getOrCreateSpider(site)
            val m1 = findMethod(
                spider.javaClass,
                "searchContent",
                String::class.java,
                Boolean::class.javaPrimitiveType,
            )
            if (m1 != null) {
                return@withContext invokeSpiderString(m1, spider, keyword, quick)
            }
            val m2 = findMethod(
                spider.javaClass,
                "searchContent",
                String::class.java,
                Boolean::class.javaPrimitiveType,
                String::class.java,
            )
            if (m2 != null) {
                return@withContext invokeSpiderString(m2, spider, keyword, quick, "1")
            }
            throw IOException("爬虫不支持 searchContent: ${site.api}")
        }

    suspend fun playerContent(
        site: VodSite,
        flag: String,
        id: String,
        flags: List<String>,
    ): String = withContext(Dispatchers.IO) {
        val spider = getOrCreateSpider(site)
        val method = findMethod(
            spider.javaClass,
            "playerContent",
            String::class.java,
            String::class.java,
            List::class.java,
        ) ?: throw IOException("爬虫不支持 playerContent: ${site.api}")
        invokeSpiderString(method, spider, flag, id, ArrayList(flags))
    }

    /**
     * 调用已加载 Spider JAR 的本地代理处理函数（供 127.0.0.1:9978/proxy 回调）。
     * 优先尝试静态 `com.github.catvod.spider.Proxy.proxy(Map)`，再回退到已实例化的 spider.proxyLocal(Map)。
     */
    suspend fun proxyLocal(params: Map<String, String>): Array<Any?>? = withContext(Dispatchers.IO) {
        val javaParams = HashMap(params)
        for (loader in classLoaders.values) {
            runCatching {
                val proxyCls = loader.loadClass("${SPIDER_PKG}Proxy")
                val method = findMethod(proxyCls, "proxy", Map::class.java)
                val res = method?.invoke(null, javaParams) as? Array<*>
                if (res != null && res.size >= 3) {
                    return@withContext Array<Any?>(res.size) { res[it] }
                }
            }
        }
        for (spider in spiderCache.values) {
            runCatching {
                val method = findMethod(spider.javaClass, "proxyLocal", Map::class.java)
                val res = method?.invoke(spider, javaParams) as? Array<*>
                if (res != null && res.size >= 3) {
                    return@withContext Array<Any?>(res.size) { res[it] }
                }
            }
        }
        null
    }

    private suspend fun getOrCreateSpider(site: VodSite): Any {
        val context = appContext ?: throw IOException("SpiderLoader 尚未初始化")
        val jarSpec = site.jar.trim()
        if (jarSpec.isEmpty()) {
            throw IOException("站点 ${site.name} 缺少 spider JAR 地址")
        }

        val cacheKey = "$jarSpec|${site.api}|${site.ext}"
        spiderCache[cacheKey]?.let { return it }

        val loader = getOrLoadClassLoader(context, jarSpec)
        val simpleName = site.api.removePrefix("csp_").trim()
        if (simpleName.isEmpty()) {
            throw IOException("无效的爬虫类名: ${site.api}")
        }
        val className = "$SPIDER_PKG$simpleName"
        val spiderClass = try {
            loader.loadClass(className)
        } catch (ex: Throwable) {
            val detail = ex.message ?: ex.javaClass.simpleName
            throw IOException("JAR 中加载爬虫类失败: $className ($detail)")
        }

        val instance = try {
            spiderClass.getDeclaredConstructor().newInstance()
        } catch (ex: Throwable) {
            val cause = (ex as? java.lang.reflect.InvocationTargetException)?.targetException ?: ex
            throw IOException("实例化爬虫失败: $className (${cause.message ?: cause.javaClass.simpleName})")
        }
        invokeSpiderInit(instance, context, site.ext)
        spiderCache[cacheKey] = instance
        return instance
    }

    private fun invokeSpiderInit(instance: Any, context: Context, ext: String) {
        val cls = instance.javaClass
        val initWithContextAndExt = findMethod(cls, "init", Context::class.java, String::class.java)
        if (initWithContextAndExt != null) {
            initWithContextAndExt.invoke(instance, context, ext)
            return
        }
        val initWithContext = findMethod(cls, "init", Context::class.java)
        if (initWithContext != null) {
            initWithContext.invoke(instance, context)
            return
        }
        val initWithExt = findMethod(cls, "init", String::class.java)
        if (initWithExt != null) {
            initWithExt.invoke(instance, ext)
        }
    }

    private suspend fun getOrLoadClassLoader(context: Context, jarSpec: String): DexClassLoader {
        val (jarUrl, expectedMd5) = parseJarSpec(jarSpec)
        classLoaders[jarUrl]?.let { return it }

        return jarMutex.withLock {
            classLoaders[jarUrl]?.let { return@withLock it }

            val jarFile = ensureJarDownloaded(context, jarUrl, expectedMd5)
            // Android 14+ (API 34+) 要求 DexClassLoader 加载的 dex/jar 必须只读
            jarFile.setReadOnly()

            val optDir = File(context.codeCacheDir, "tvbox_dex/${jarUrl.hashCode().toUInt().toString(16)}")
                .apply { mkdirs() }
            val libDir = extractNativeLibs(jarFile, File(optDir, "lib"))

            val loader = DexClassLoader(
                jarFile.absolutePath,
                optDir.absolutePath,
                libDir?.absolutePath,
                context.classLoader,
            )

            // 标准 TVBox 约定：加载后先调用 com.github.catvod.spider.Init.init(Context)
            // 若 Init 类存在但初始化抛异常（如缺依赖），必须立即失败，避免后续 Guard native 层触发 JNI obj==null 崩溃
            val initCls = try {
                loader.loadClass("${SPIDER_PKG}Init")
            } catch (_: ClassNotFoundException) {
                null
            }
            if (initCls != null) {
                val initMethod = try {
                    initCls.getMethod("init", Context::class.java)
                } catch (_: NoSuchMethodException) {
                    null
                }
                if (initMethod != null) {
                    try {
                        initMethod.invoke(null, context)
                    } catch (ex: Throwable) {
                        val cause = (ex as? java.lang.reflect.InvocationTargetException)?.targetException ?: ex
                        log.e("Spider Init.init(Context) 失败", cause)
                        throw IOException("Spider Init 初始化失败: ${cause.message ?: cause.javaClass.simpleName}")
                    }
                }
            }

            // 初始化 Proxy 端口（兼容部分 JAR 通过 Proxy.init() / Proxy.setPort() 探活 9978）
            runCatching {
                val proxyCls = loader.loadClass("${SPIDER_PKG}Proxy")
                findMethod(proxyCls, "init")?.invoke(null)
            }

            classLoaders[jarUrl] = loader
            loader
        }
    }

    private fun ensureJarDownloaded(context: Context, jarUrl: String, expectedMd5: String?): File {
        val dir = File(context.cacheDir, "tvbox_jars").apply { mkdirs() }
        val fileName = "${expectedMd5 ?: jarUrl.hashCode().toUInt().toString(16)}.jar"
        val target = File(dir, fileName)

        if (target.exists() && target.length() > 100) {
            if (expectedMd5.isNullOrBlank() || md5Hex(target).equals(expectedMd5, ignoreCase = true)) {
                return target
            }
        }

        if (!jarUrl.startsWith("http", ignoreCase = true)) {
            throw IOException("不支持的 spider JAR 协议: $jarUrl")
        }

        log.i("下载 TVBox spider JAR: $jarUrl")
        val request = Request.Builder()
            .url(jarUrl)
            .header("User-Agent", TVBOX_USER_AGENT)
            .get()
            .build()

        val bytes = httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("下载 spider JAR 失败: HTTP ${resp.code}")
            }
            resp.body?.bytes() ?: throw IOException("spider JAR 响应为空")
        }

        val zipStart = findZipHeaderOffset(bytes)
        val payload = if (zipStart > 0) bytes.copyOfRange(zipStart, bytes.size) else bytes

        val tmp = File(dir, "$fileName.tmp")
        if (target.exists()) target.setWritable(true)
        tmp.writeBytes(payload)
        if (!tmp.renameTo(target)) {
            target.writeBytes(payload)
            tmp.delete()
        }
        return target
    }

    private fun parseJarSpec(spec: String): Pair<String, String?> {
        val idx = spec.indexOf(";md5;", ignoreCase = true)
        return if (idx >= 0) {
            val url = spec.substring(0, idx).trim()
            val md5 = spec.substring(idx + 5).trim().ifEmpty { null }
            url to md5
        } else {
            spec.trim() to null
        }
    }

    private fun extractNativeLibs(jarFile: File, targetDir: File): File? {
        return runCatching {
            val abis = Build.SUPPORTED_ABIS.orEmpty()
            var extracted = false
            ZipFile(jarFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val name = entry.name
                    if (entry.isDirectory || !name.startsWith("lib/") || !name.endsWith(".so")) continue
                    val parts = name.split("/")
                    if (parts.size < 3) continue
                    val abi = parts[1]
                    if (abis.isNotEmpty() && abi !in abis) continue
                    val outDir = File(targetDir, abi).apply { mkdirs() }
                    val outFile = File(outDir, parts.last())
                    zip.getInputStream(entry).use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    extracted = true
                }
            }
            if (extracted) {
                // 优先返回匹配最高优先级 ABI 的子目录
                val bestAbi = abis.firstOrNull { File(targetDir, it).isDirectory }
                if (bestAbi != null) File(targetDir, bestAbi) else targetDir
            } else null
        }.getOrNull()
    }

    private fun findZipHeaderOffset(bytes: ByteArray): Int {
        val limit = (bytes.size - 4).coerceAtMost(4096)
        for (i in 0..limit) {
            if (bytes[i] == 0x50.toByte() &&
                bytes[i + 1] == 0x4B.toByte() &&
                bytes[i + 2] == 0x03.toByte() &&
                bytes[i + 3] == 0x04.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun md5Hex(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun invokeSpiderString(method: Method, target: Any, vararg args: Any?): String {
        return try {
            (method.invoke(target, *args) as? String).orEmpty()
        } catch (ex: java.lang.reflect.InvocationTargetException) {
            val cause = ex.targetException ?: ex
            throw IOException(cause.message ?: cause.javaClass.simpleName, cause)
        }
    }

    private fun findMethod(cls: Class<*>, name: String, vararg params: Class<*>?): Method? {
        return try {
            cls.getMethod(name, *params)
        } catch (_: NoSuchMethodException) {
            null
        }
    }
}
