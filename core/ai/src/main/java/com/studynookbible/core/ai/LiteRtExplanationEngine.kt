package com.studynookbible.core.ai

import android.content.Context
import android.os.StatFs
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.studynookbible.core.domain.ExplanationEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class LiteRtExplanationEngine @Inject constructor(@ApplicationContext private val context: Context) : ExplanationEngine {
    private val modelFile get() = File(context.filesDir, "offline-study.litertlm")
    /** The loaded model, kept between prompts because loading it takes several seconds. */
    private var loaded: Engine? = null
    private val lock = Mutex()
    private val releases = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun isModelInstalled() = modelFile.isFile && modelFile.length() > 0

    override fun modelStatus(): String {
        if (!isModelInstalled()) return "No offline model installed. Download Gemma 4 E2B or import a compatible .litertlm file."
        val hash = context.getSharedPreferences("offline_model", Context.MODE_PRIVATE).getString("sha256", "not recorded")
        return "Compatible LiteRT-LM model installed · ${modelFile.length() / (1024 * 1024)} MB · SHA-256 $hash"
    }

    override suspend fun importAndVerify(source: InputStream): String = installModel(source, -1L) { _, _ -> }

    override suspend fun downloadRecommendedModel(onProgress: (Long, Long) -> Unit): String = withContext(Dispatchers.IO) {
        val connection = (URL(RECOMMENDED_MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "StudyNookBible-OfflineStudy/1.0")
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "Model download failed (HTTP ${connection.responseCode})" }
            val total = connection.contentLengthLong
            require(total in 1_000_000_000L..4_000_000_000L) { "The model download size was unexpected; no model was installed." }
            val available = StatFs(context.filesDir.absolutePath).availableBytes
            require(available > total + 300L * 1024 * 1024) { "Free at least ${(total + 300L*1024*1024)/(1024*1024)} MB on this device, then try again." }
            onProgress(0L,total)
            connection.inputStream.use { installModel(it,total,onProgress) }
        } finally { connection.disconnect() }
    }

    private suspend fun installModel(source: InputStream, expectedSize: Long, onProgress: (Long,Long) -> Unit): String = withContext(Dispatchers.IO) {
        val temp = File(context.filesDir, "offline-study.pending.litertlm")
        val previous = File(context.filesDir, "offline-study.litertlm.previous")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var size = 0L
            source.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(1024 * 512)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        size += count
                        require(size <= 4L * 1024 * 1024 * 1024) { "Model package exceeds the 4 GB import limit" }
                        digest.update(buffer,0,count)
                        output.write(buffer,0,count)
                        onProgress(size, if(expectedSize>0) expectedSize else size)
                    }
                }
            }
            require(size > 0) { "The selected model is empty" }
            require(expectedSize <= 0 || size == expectedSize) { "Model download ended early. Check your connection and try again." }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            Engine(EngineConfig(modelPath=temp.absolutePath,backend=Backend.CPU(),cacheDir=context.cacheDir.absolutePath)).use { it.initialize() }
            currentCoroutineContext().ensureActive()
            previous.delete()
            release()
            if(modelFile.exists()) check(modelFile.renameTo(previous)) { "Could not preserve the current model" }
            if(!temp.renameTo(modelFile)) {
                if(previous.exists()) previous.renameTo(modelFile)
                error("Could not activate the verified model")
            }
            previous.delete()
            context.getSharedPreferences("offline_model",Context.MODE_PRIVATE).edit().putString("sha256",hash).putLong("size",size).putString("model_name","Gemma 4 E2B IT").apply()
            "Gemma 4 E2B installed · ${size/(1024*1024)} MB · SHA-256 $hash"
        } catch(error:Throwable) {
            temp.delete()
            if(!modelFile.exists() && previous.exists()) previous.renameTo(modelFile)
            throw error
        }
    }

    override suspend fun removeModel() = withContext(Dispatchers.IO) {
        release()
        modelFile.delete()
        context.getSharedPreferences("offline_model",Context.MODE_PRIVATE).edit().clear().apply()
    }

    override fun generate(prompt: String): Flow<String> = flow {
        check(isModelInstalled()) { "Download or import a compatible offline model first" }
        val reply = StringBuilder()
        // One prompt at a time; the lock also keeps release() from closing the model mid-reply.
        lock.withLock {
            val engine = loaded ?: Engine(config()).also { it.initialize(); loaded = it }
            engine.createConversation().use { conversation ->
                conversation.sendMessageAsync(prompt).collect { message ->
                    message.contents.contents.filterIsInstance<Content.Text>().forEach { reply.append(it.text) }
                    emit(reply.toString())
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun release() {
        releases.launch {
            lock.withLock {
                loaded?.close()
                loaded = null
            }
        }
    }

    private fun config() = EngineConfig(modelPath = modelFile.absolutePath, backend = Backend.CPU(), cacheDir = context.cacheDir.absolutePath)

    companion object {
        const val RECOMMENDED_MODEL_URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm?download=true"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AiBindings {
    @Provides @Singleton fun engine(impl: LiteRtExplanationEngine): ExplanationEngine = impl
}
