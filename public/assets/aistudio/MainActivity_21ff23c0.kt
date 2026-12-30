package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ApiKeyStore
import com.example.data.local.AppDatabase
import com.example.data.local.FolderStore
import com.example.data.local.LanguageStore
import com.example.data.local.LocaleHelper
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.GeminiRestReceiptParserRepository
import com.example.data.repository.WalletRepository
import com.example.ui.ExpenseViewModel
import com.example.ui.ExpenseViewModelFactory
import com.example.ui.SnapLedgerScreen
import com.example.ui.theme.SnapLedgerTheme

class MainActivity : ComponentActivity() {

    private lateinit var languageStore: LanguageStore

    private val viewModel: ExpenseViewModel by viewModels {
        val db = AppDatabase.getInstance(applicationContext)
        val apiKeyStore = ApiKeyStore(applicationContext)
        val folderStore = FolderStore(applicationContext)
        val exchangeRateRepository = ExchangeRateRepository(applicationContext)
        ExpenseViewModelFactory(
            expenseRepository = ExpenseRepository(db.expenseDao()),
            walletRepository = WalletRepository(db.walletDao()),
            receiptParserRepository = GeminiRestReceiptParserRepository(apiKeyStore),
            apiKeyStore = apiKeyStore,
            folderStore = folderStore,
            exchangeRateRepository = exchangeRateRepository
        )
    }

    private var sharedImageUris by mutableStateOf<List<Uri>>(emptyList())

    override fun attachBaseContext(newBase: Context) {
        val savedLanguage = LocaleHelper.getSavedLanguage(newBase)
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, savedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        languageStore = LanguageStore(applicationContext)
        sharedImageUris = extractSharedImageUris(intent)

        setContent {
            val currentLanguage by languageStore.language.collectAsStateWithLifecycle()
            val baseConfig = LocalConfiguration.current
            val localizedConfig = remember(baseConfig, currentLanguage) {
                LocaleHelper.createLocalizedConfig(baseConfig, currentLanguage)
            }
            val localizedContext = remember(this, currentLanguage) {
                LocaleHelper.wrapActivityContext(this, currentLanguage)
            }

            CompositionLocalProvider(
                LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalResources provides localizedContext.resources
            ) {
                SnapLedgerTheme {
                    SnapLedgerScreen(
                        viewModel = viewModel,
                        currentLanguage = currentLanguage,
                        onSelectLanguage = { selected ->
                            languageStore.setLanguage(selected)
                            val localizedCtx = LocaleHelper.wrapActivityContext(this, selected)
                            viewModel.notifyMessage(
                                localizedCtx.getString(R.string.msg_language_updated, selected.nativeName)
                            )
                        },
                        sharedImageUris = sharedImageUris,
                        onSharedImagesConsumed = { sharedImageUris = emptyList() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incoming = extractSharedImageUris(intent)
        if (incoming.isNotEmpty()) {
            sharedImageUris = incoming
        }
    }

    private fun extractSharedImageUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        if (intent.type?.startsWith("image/") != true) return emptyList()

        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                uris.orEmpty().filterNotNull()
            }
            else -> emptyList()
        }
    }
}
