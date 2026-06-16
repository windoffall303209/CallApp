package com.example.touchapplauncher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import com.example.touchapplauncher.data.AppDatabase
import com.example.touchapplauncher.data.AppEntity
import com.example.touchapplauncher.data.AppRepository
import com.example.touchapplauncher.databinding.ActivityMainBinding
import com.example.touchapplauncher.ui.AppAdapter
import com.example.touchapplauncher.voice.audio.VoiceRecorder
import com.example.touchapplauncher.voice.matching.VoiceSearchEngine
import com.example.touchapplauncher.voice.matching.VoiceSearchResult
import com.example.touchapplauncher.voice.mfcc.MfccCodec
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: AppRepository
    private lateinit var adapter: AppAdapter
    private lateinit var voiceRecorder: VoiceRecorder
    private val voiceSearchEngine = VoiceSearchEngine()

    private var pendingVoiceAction: (() -> Unit)? = null
    private var packageReceiverRegistered = false
    private var latestApps: List<AppEntity> = emptyList()
    private var searchQuery: String = ""

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            lifecycleScope.launch {
                repository.syncLauncherApps()
            }
        }
    }

    private val microphonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingVoiceAction
        pendingVoiceAction = null
        if (granted && action != null) {
            action()
        } else {
            Toast.makeText(this, "Không có quyền Micro, hãy chọn app bằng chạm", Toast.LENGTH_SHORT).show()
            setMenuHidden(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val db = AppDatabase.getInstance(applicationContext)
        repository = AppRepository(applicationContext, db.appDao(), db.voiceSampleDao())
        voiceRecorder = VoiceRecorder(applicationContext)

        adapter = AppAdapter(
            onClick = { app ->
                lifecycleScope.launch {
                    launchPackage(app.packageName)
                }
            },
            onMicClick = { app ->
                confirmAndRecordSample(app)
            }
        )

        setupRecyclerView()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                db.appDao().observeApps().collect { apps ->
                    latestApps = apps
                    submitFilteredApps()
                }
            }
        }

        binding.searchButton.setOnClickListener {
            toggleSearch()
        }
        binding.footerTitle.setOnClickListener {
            setMenuHidden(true)
        }
        binding.showMenuButton.setOnClickListener {
            searchQuery = ""
            binding.searchEditText.setText("")
            adapter.submitList(latestApps)
            setMenuHidden(false)
        }
        binding.headerVoiceSearchButton.setOnClickListener {
            runVoiceSearch()
        }
        binding.voiceSearchButton.setOnClickListener {
            runVoiceSearch()
        }
        binding.searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString().orEmpty()
                submitFilteredApps()
            }

            override fun afterTextChanged(s: Editable?) = Unit
        })
        setMenuHidden(loadMenuHiddenState())

        maybeAskUsageAccess()
    }

    override fun onStart() {
        super.onStart()
        registerPackageReceiver()
    }

    override fun onResume() {
        super.onResume()

        lifecycleScope.launch {
            repository.syncLauncherApps()
        }
    }

    override fun onStop() {
        unregisterPackageReceiver()
        super.onStop()
    }

    private fun setupRecyclerView() {
        binding.appRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.appRecyclerView.adapter = adapter
        binding.appRecyclerView.itemAnimator = null

        // Rail/cables vẽ phía dưới item, nhưng chỉ ở khoảng giữa các cục metal
        binding.appRecyclerView.addItemDecoration(RailsGapDecoration(this))

        // Cuộn nhanh xong sẽ dừng vào đúng 1 item gần nhất
        LinearSnapHelper().attachToRecyclerView(binding.appRecyclerView)
    }

    private fun submitFilteredApps() {
        val normalizedQuery = normalizeSearchText(searchQuery)
        val filteredApps = if (normalizedQuery.isBlank()) {
            latestApps
        } else {
            latestApps.filter { app ->
                normalizeSearchText(app.appName).contains(normalizedQuery) ||
                        normalizeSearchText(app.packageName).contains(normalizedQuery)
            }
        }

        adapter.submitList(filteredApps)
    }

    private fun toggleSearch() {
        val showingSearch = binding.searchEditText.visibility == View.VISIBLE
        if (showingSearch) {
            binding.searchEditText.setText("")
            binding.searchEditText.visibility = View.GONE
            binding.headerTitle.visibility = View.VISIBLE
            hideKeyboard()
        } else {
            binding.headerTitle.visibility = View.GONE
            binding.searchEditText.visibility = View.VISIBLE
            binding.searchEditText.requestFocus()
            showKeyboard()
        }
    }

    private fun setMenuHidden(hidden: Boolean) {
        getSharedPreferences("settings", MODE_PRIVATE)
            .edit()
            .putBoolean("menu_hidden", hidden)
            .apply()

        binding.hiddenModeContainer.visibility = if (hidden) View.VISIBLE else View.GONE
        if (hidden) hideKeyboard()
    }

    private fun loadMenuHiddenState(): Boolean {
        return getSharedPreferences("settings", MODE_PRIVATE)
            .getBoolean("menu_hidden", false)
    }

    private fun normalizeSearchText(value: String): String {
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase(Locale.ROOT)
    }

    private fun showKeyboard() {
        binding.searchEditText.post {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(binding.searchEditText, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun registerPackageReceiver() {
        if (packageReceiverRegistered) return

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }

        ContextCompat.registerReceiver(
            this,
            packageReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        packageReceiverRegistered = true
    }

    private fun unregisterPackageReceiver() {
        if (!packageReceiverRegistered) return

        runCatching {
            unregisterReceiver(packageReceiver)
        }

        packageReceiverRegistered = false
    }

    private fun runWithMicrophonePermission(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
            return
        }
        pendingVoiceAction = action
        microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun confirmAndRecordSample(app: AppEntity) {
        val index = latestApps.indexOfFirst { it.packageName == app.packageName }
        val message = buildString {
            latestApps.getOrNull(index - 1)?.let { append(it.appName).append('\n') }
            append("▶ ").append(app.appName)
            latestApps.getOrNull(index + 1)?.let { append('\n').append(it.appName) }
            append("\n\nXác nhận đúng app rồi bắt đầu ghi mẫu giọng nói.")
        }

        AlertDialog.Builder(this)
            .setTitle("Ghi mẫu: ${app.appName}")
            .setMessage(message)
            .setPositiveButton("Bắt đầu") { _, _ ->
                runWithMicrophonePermission { recordSample(app) }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun recordSample(app: AppEntity) {
        lifecycleScope.launch {
            setBusyMessage("Đang ghi mẫu cho ${app.appName}...")
            val result = runCatching {
                val audio = voiceRecorder.recordCommand()
                val mfcc = voiceSearchEngine.extractForStorage(audio)
                repository.saveVoiceSample(app, audio.durationMs, MfccCodec.encode(mfcc))
                audio.durationMs
            }
            clearBusyMessage()
            result
                .onSuccess { duration ->
                    Toast.makeText(this@MainActivity, "Đã lưu mẫu ${duration}ms cho ${app.appName}", Toast.LENGTH_SHORT).show()
                }
                .onFailure { error ->
                    Toast.makeText(this@MainActivity, "Không ghi được mẫu: ${error.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun runVoiceSearch() {
        runWithMicrophonePermission {
            lifecycleScope.launch {
                setBusyMessage("Đang nghe lệnh...")
                val result = runCatching {
                    val audio = voiceRecorder.recordCommand()
                    val samples = repository.getVoiceSamples()
                    voiceSearchEngine.search(audio, samples)
                }
                clearBusyMessage()
                result
                    .onSuccess { handleVoiceSearchResult(it) }
                    .onFailure { error ->
                        Toast.makeText(this@MainActivity, "Không tìm thấy app tương ứng: ${error.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    private fun handleVoiceSearchResult(result: VoiceSearchResult) {
        when (result) {
            is VoiceSearchResult.NoMatch -> {
                Toast.makeText(this, "Không tìm thấy app tương ứng", Toast.LENGTH_LONG).show()
            }
            is VoiceSearchResult.DirectMatch -> {
                lifecycleScope.launch {
                    repository.markVoiceSampleUsed(result.candidate.sampleId)
                    val app = latestApps.firstOrNull { it.packageName == result.candidate.packageName }
                    if (app != null) {
                        adapter.submitList(listOf(app))
                        setMenuHidden(false)
                    }
                    Toast.makeText(
                        this@MainActivity,
                        "Khớp ${result.candidate.appName}: ${result.candidate.score.toInt()} điểm",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            is VoiceSearchResult.ReducedMenu -> showVoiceCandidates(result.candidates, "Kết quả gần đúng")
            is VoiceSearchResult.TargetGroup -> showVoiceCandidates(result.candidates, "Nhóm kết quả")
        }
    }

    private fun showVoiceCandidates(candidates: List<com.example.touchapplauncher.voice.matching.VoiceCandidate>, title: String) {
        val packages = candidates.map { it.packageName }.toSet()
        val apps = latestApps.filter { it.packageName in packages }
        adapter.submitList(apps)
        setMenuHidden(false)
        Toast.makeText(
            this,
            "$title: " + candidates.joinToString { "${it.appName} ${it.score.toInt()}" },
            Toast.LENGTH_LONG
        ).show()
    }

    private fun setBusyMessage(message: String) {
        binding.searchEditText.visibility = View.GONE
        binding.headerTitle.visibility = View.VISIBLE
        binding.headerTitle.text = if (message.contains("nghe", ignoreCase = true)) "Đang nghe" else message
        binding.hiddenPromptText.text = message
    }

    private fun clearBusyMessage() {
        binding.headerTitle.text = "Mở app bằng chạm"
        binding.hiddenPromptText.text = "Hãy ra lệnh gọi app hoặc chuyển về chế độ Menu"
    }

    private suspend fun launchPackage(packageName: String): Boolean {
        val opened = repository.launchApp(packageName)

        if (!opened) {
            Toast.makeText(
                this@MainActivity,
                "Không mở được ${appNameForPackage(packageName)}",
                Toast.LENGTH_SHORT
            ).show()

            repository.syncLauncherApps()
        }

        return opened
    }

    private fun appNameForPackage(packageName: String): String {
        return latestApps.firstOrNull { it.packageName == packageName }?.appName ?: packageName
    }

    private fun maybeAskUsageAccess() {
        if (repository.hasUsageAccess()) return

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        if (prefs.getBoolean("asked_usage_access", false)) return

        prefs.edit()
            .putBoolean("asked_usage_access", true)
            .apply()

        AlertDialog.Builder(this)
            .setTitle("Bật quyền thời gian sử dụng")
            .setMessage(
                "Để sắp xếp app theo lần dùng gần nhất của toàn hệ thống, " +
                        "hãy bật quyền Usage Access cho app này. Nếu bỏ qua, app vẫn chạy offline " +
                        "và sẽ ghi nhận thời gian mở app qua menu này."
            )
            .setPositiveButton("Mở cài đặt") { _, _ ->
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            .setNegativeButton("Để sau", null)
            .show()
    }
}
