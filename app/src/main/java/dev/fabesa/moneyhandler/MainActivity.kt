package dev.fabesa.moneyhandler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import dev.fabesa.moneyhandler.accounts.AccountsScreen
import dev.fabesa.moneyhandler.accounts.AccountDetailScreen
import dev.fabesa.moneyhandler.accounts.AccountsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this)[AccountsViewModel::class.java]
        setContent { MoneyHandlerApp(model) }
    }
}

@Composable
fun MoneyHandlerApp(model: AccountsViewModel) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF9ED9C5))
    } else {
        lightColorScheme(primary = Color(0xFF124F42))
    }
    MaterialTheme(colorScheme = colors) {
        Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
            if (model.selectedAccount != null) {
                BackHandler { model.closeAccount() }
                AccountDetailScreen(model, insets)
            } else AccountsScreen(model, insets)
        }
    }
}
