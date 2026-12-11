package com.portfoman

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portfoman.data.AccountEntity
import com.portfoman.data.CategoryEntity
import com.portfoman.data.FinanceRepository
import com.portfoman.data.TransactionEntity
import com.portfoman.sms.SmsInboxImporter
import com.portfoman.ui.theme.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = FinanceRepository(this)
        setContent { PortfoManApp(repository) }
    }
}

private enum class Tab(val title: String) { HOME("خانه"), TRANSACTIONS("تراکنش‌ها"), ACCOUNTS("حساب‌ها"), SETTINGS("تنظیمات") }

@Composable
private fun PortfoManApp(repository: FinanceRepository) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("portfoman", 0) }
    var paletteId by remember { mutableStateOf(preferences.getString("palette", "emerald") ?: "emerald") }
    val palette = paletteById(paletteId)
    val accounts by repository.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val transactions by repository.transactions.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(Tab.HOME) }
    var showTransactionDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showRestoreWarning by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { repository.initialize() }

    val exportLauncher = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = com.portfoman.data.BackupManager(repository.dao).exportJson()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                statusMessage = "فایل پشتیبان ذخیره شد"
            }.onFailure { statusMessage = "ذخیره پشتیبان ناموفق بود: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("فایل خوانده نشد")
                com.portfoman.data.BackupManager(repository.dao).importJson(json)
                statusMessage = "بازیابی پشتیبان انجام شد"
            }.onFailure { statusMessage = "بازیابی ناموفق بود: ${it.message}" }
        }
    }
    val smsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.RECEIVE_SMS] == true && result[Manifest.permission.READ_SMS] == true
        statusMessage = if (granted) "دسترسی پیامک فعال شد" else "برای دریافت خودکار و ورود پیامک‌ها، هر دو مجوز لازم است"
        if (granted) scope.launch {
            val count = SmsInboxImporter(context, repository).importRecent()
            statusMessage = "$count پیامک بانکی وارد شد"
        }
    }

    MaterialTheme(colorScheme = colorScheme(palette)) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PortfoMan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("مدیریت مالی شخصی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                        Icon(Icons.Default.AccountBalanceWallet, null, Modifier.padding(11.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        val icon = when (tab) {
                            Tab.HOME -> Icons.Default.Home
                            Tab.TRANSACTIONS -> Icons.Default.ReceiptLong
                            Tab.ACCOUNTS -> Icons.Default.AccountBalanceWallet
                            Tab.SETTINGS -> Icons.Default.Settings
                        }
                        NavigationBarItem(selected = selectedTab == tab, onClick = { selectedTab = tab }, icon = { Icon(icon, null) }, label = { Text(tab.title) })
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab == Tab.HOME || selectedTab == Tab.TRANSACTIONS) {
                    FloatingActionButton(onClick = { showTransactionDialog = true }) { Icon(Icons.Default.Add, contentDescription = "ثبت تراکنش") }
                } else if (selectedTab == Tab.ACCOUNTS) {
                    FloatingActionButton(onClick = { showAccountDialog = true }) { Icon(Icons.Default.Add, contentDescription = "افزودن حساب") }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selectedTab) {
                    Tab.HOME -> Dashboard(repository, accounts, transactions, onAdd = { showTransactionDialog = true })
                    Tab.TRANSACTIONS -> TransactionList(transactions)
                    Tab.ACCOUNTS -> AccountList(accounts, transactions)
                    Tab.SETTINGS -> SettingsScreen(
                        paletteId = paletteId,
                        statusMessage = statusMessage,
                        onPalette = { paletteId = it; preferences.edit().putString("palette", it).apply() },
                        onSmsSetup = {
                            val needed = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                            val missing = needed.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
                            if (missing.isEmpty()) scope.launch {
                                val count = SmsInboxImporter(context, repository).importRecent()
                                statusMessage = "$count پیامک بانکی وارد شد"
                            } else smsPermissionLauncher.launch(needed)
                        },
                        onExport = { exportLauncher.launch("portfoman-backup.json") },
                        onImport = { showRestoreWarning = true },
                        onSaveSender = { bankKey, sender -> preferences.edit().putString("sms_sender_$bankKey", sender).apply(); statusMessage = "شناسه فرستنده ذخیره شد" }
                    )
                }
                if (statusMessage.isNotBlank()) {
                    Text(statusMessage, Modifier.align(Alignment.BottomCenter).padding(12.dp).background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(12.dp)).padding(12.dp), color = MaterialTheme.colorScheme.inverseOnSurface)
                }
            }
        }
    }

    if (showTransactionDialog) {
        TransactionDialog(repository, accounts, onDismiss = { showTransactionDialog = false }, onSave = { type, amount, accountId, category, note, targetAccountId ->
            scope.launch {
                repository.addTransaction(type, amount, accounts.firstOrNull { it.id == accountId }?.currency ?: "IRR", accountId, category, note, targetAccountId)
                showTransactionDialog = false
                statusMessage = "تراکنش ثبت شد"
            }
        })
    }
    if (showRestoreWarning) {
        AlertDialog(
            onDismissRequest = { showRestoreWarning = false },
            title = { Text("بازیابی پشتیبان") },
            text = { Text("بازیابی، اطلاعات فعلی برنامه را با اطلاعات فایل جایگزین می‌کند. قبل از ادامه، از اطلاعات فعلی هم پشتیبان بگیر.") },
            confirmButton = { TextButton(onClick = { showRestoreWarning = false; importLauncher.launch(arrayOf("application/json", "text/json")) }) { Text("انتخاب فایل و ادامه") } },
            dismissButton = { TextButton(onClick = { showRestoreWarning = false }) { Text("انصراف") } }
        )
    }
    if (showAccountDialog) {
        AccountDialog(onDismiss = { showAccountDialog = false }, onSave = { name, bank, opening, currency ->
            scope.launch {
                repository.dao.upsertAccount(AccountEntity(name = name, bankKey = bank.takeIf { it.isNotBlank() }, openingBalance = opening, currency = currency))
                showAccountDialog = false
                statusMessage = "حساب جدید اضافه شد"
            }
        })
    }
}

@Composable
private fun Dashboard(repository: FinanceRepository, accounts: List<AccountEntity>, transactions: List<TransactionEntity>, onAdd: () -> Unit) {
    val month = remember { FinanceRepository.monthBoundsMillis() }
    val monthTransactions = transactions.filter { it.timestamp >= month.first && it.timestamp < month.second }
    val income = monthTransactions.filter { it.type == "INCOME" && it.currency == "IRR" }.sumOf { it.amount }
    val expense = monthTransactions.filter { it.type == "EXPENSE" && it.currency == "IRR" }.sumOf { it.amount }
    val balance = accounts.filter { it.currency == "IRR" }.sumOf { it.openingBalance } + transactions.filter { it.currency == "IRR" }.sumOf {
        when (it.type) { "INCOME" -> it.amount; "EXPENSE" -> -it.amount; else -> 0L }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(22.dp)) {
                    Text("موجودی کل حساب‌های تومانی", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
                    Text("${money(balance)} تومان", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = MaterialTheme.colorScheme.primary)) { Icon(Icons.Default.Add, null); Text("ثبت تراکنش") }
                        Text("${accounts.size} حساب فعال", Modifier.align(Alignment.CenterVertically), color = Color.White)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("درآمد این ماه", income, true, Modifier.weight(1f))
                SummaryCard("هزینه این ماه", expense, false, Modifier.weight(1f))
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("خلاصه ${com.portfoman.data.PersianCalendar.currentMonthTitle()}", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("مانده درآمد و هزینه")
                        Text("${money(income - expense)} تومان", fontWeight = FontWeight.Bold, color = if (income >= expense) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    LinearProgressIndicator(progress = { if (income > 0) (expense.toFloat() / income).coerceIn(0f, 1f) else 0f }, Modifier.fillMaxWidth().padding(top = 12.dp))
                    Text("${monthTransactions.size} تراکنش در این ماه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text("تراکنش‌های اخیر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(transactions.take(5)) { TransactionRow(it) }
    }
}

@Composable
private fun SummaryCard(title: String, value: Long, positive: Boolean, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (positive) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null, tint = if (positive) Color(0xFF16866B) else MaterialTheme.colorScheme.error)
                Text(title, style = MaterialTheme.typography.labelMedium)
            }
            Text("${money(value)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("تومان", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TransactionList(transactions: List<TransactionEntity>) {
    if (transactions.isEmpty()) EmptyState("هنوز تراکنشی ثبت نشده است")
    else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 90.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(transactions) { TransactionRow(it) }
    }
}

@Composable
private fun TransactionRow(tx: TransactionEntity) {
    val isIncome = tx.type == "INCOME"
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                Icon(if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward, null, Modifier.padding(10.dp), tint = if (isIncome) Color(0xFF16866B) else MaterialTheme.colorScheme.error)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(tx.categoryName, fontWeight = FontWeight.SemiBold)
                Text(tx.note.ifBlank { if (tx.source.startsWith("BANK_SMS")) "ثبت از پیامک بانک" else "ثبت دستی" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${if (isIncome) "+" else "−"}${money(tx.amount)}", fontWeight = FontWeight.Bold, color = if (isIncome) Color(0xFF16866B) else MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun AccountList(accounts: List<AccountEntity>, transactions: List<TransactionEntity>) {
    if (accounts.isEmpty()) EmptyState("هنوز حسابی وجود ندارد")
    else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 90.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(accounts) { account ->
            val net = transactions.filter { (it.accountId == account.id || it.targetAccountId == account.id) && it.currency == account.currency }.sumOf {
                when (it.type) { "INCOME" -> it.amount; "EXPENSE" -> -it.amount; "TRANSFER" -> if (it.accountId == account.id) -it.amount else if (it.targetAccountId == account.id) it.amount else 0L; else -> 0L }
            }
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalanceWallet, null, tint = MaterialTheme.colorScheme.primary)
                        Text(account.name, Modifier.weight(1f).padding(horizontal = 10.dp), fontWeight = FontWeight.Bold)
                        Text(account.currency)
                    }
                    Text("${money(account.openingBalance + net)} ${if (account.currency == "IRR") "تومان" else account.currency}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (account.smsBalance != null) Text("آخرین موجودی پیامکی: ${money(account.smsBalance)} تومان", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (account.bankKey != null) Text("اتصال پیامک: ${account.bankKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(paletteId: String, statusMessage: String, onPalette: (String) -> Unit, onSmsSetup: () -> Unit, onExport: () -> Unit, onImport: () -> Unit, onSaveSender: (String, String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 90.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Palette, null, tint = MaterialTheme.colorScheme.primary); Text("انتخاب پوسته رنگی", Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(12.dp))
                    palettes.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { palette ->
                                Column(Modifier.weight(1f).clickable { onPalette(palette.id) }.background(if (paletteId == palette.id) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(28.dp).background(palette.primary, CircleShape))
                                    Text(palette.title, style = MaterialTheme.typography.labelSmall)
                                    if (paletteId == palette.id) Text("انتخاب‌شده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("مدیریت پیامک بانکی", fontWeight = FontWeight.Bold)
                    Text("دریافت خودکار پیامک‌های جدید و ورود پیامک‌های قبلی از صندوق پیامک گوشی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onSmsSetup, modifier = Modifier.fillMaxWidth()) { Text("فعال‌سازی دسترسی و ورود پیامک‌ها") }
                    if (statusMessage.isNotBlank()) Text(statusMessage, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            SenderMappingCard(onSaveSender)
        }
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("حریم خصوصی و پشتیبان‌گیری", fontWeight = FontWeight.Bold)
                    Text("اطلاعات مالی در پایگاه داده محلی گوشی ذخیره می‌شود. این نسخه برای کارکرد اصلی به اینترنت یا VPS نیاز ندارد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("خروجی گرفتن از فایل پشتیبان") }
                    OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("بازیابی از فایل پشتیبان") }
                    Text("فایل پشتیبان فعلاً رمزگذاری نشده است؛ آن را در فضای امن نگهداری کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item { Text("نسخه 0.1.0 · اجرای کاملاً محلی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun SenderMappingCard(onSave: (String, String) -> Unit) {
    var sender by remember { mutableStateOf("") }
    var bankKey by remember { mutableStateOf("melli") }
    var expanded by remember { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("شناسه فرستنده پیامک بانک", fontWeight = FontWeight.Bold)
            Text("اگر شماره فرستنده پیامک بانک در متن پیامک مشخص نیست، آن را یک‌بار به بانک مربوط متصل کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(sender, { sender = it }, label = { Text("شماره یا شناسه فرستنده") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(com.portfoman.sms.BankDirectory.banks.firstOrNull { it.key == bankKey }?.title ?: bankKey)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    com.portfoman.sms.BankDirectory.banks.forEach { bank -> DropdownMenuItem(text = { Text(bank.title) }, onClick = { bankKey = bank.key; expanded = false }) }
                }
            }
            Button(onClick = { if (sender.isNotBlank()) { onSave(bankKey, sender.trim()); sender = "" } }, enabled = sender.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("ذخیره اتصال فرستنده") }
        }
    }
}

@Composable
private fun TransactionDialog(repository: FinanceRepository, accounts: List<AccountEntity>, onDismiss: () -> Unit, onSave: (String, Long, Long, CategoryEntity, String, Long?) -> Unit) {
    var type by remember { mutableStateOf("EXPENSE") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var accountId by remember(accounts) { mutableLongStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var targetAccountId by remember { mutableLongStateOf(0L) }
    val categories by repository.categories(type).collectAsStateWithLifecycle(initialValue = emptyList())
    var categoryId by remember { mutableLongStateOf(0L) }
    val category = categories.firstOrNull { it.id == categoryId } ?: categories.firstOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت تراکنش جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE"; categoryId = 0L }, label = { Text("هزینه") })
                    FilterChip(selected = type == "INCOME", onClick = { type = "INCOME"; categoryId = 0L }, label = { Text("درآمد") })
                    FilterChip(selected = type == "TRANSFER", onClick = { type = "TRANSFER"; categoryId = 0L }, label = { Text("انتقال") })
                }
                val selectedAccount = accounts.firstOrNull { it.id == accountId }
                OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("مبلغ به ${if (selectedAccount?.currency == "IRR") "تومان" else selectedAccount?.currency ?: "واحد پول"}") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text("حساب", style = MaterialTheme.typography.labelMedium)
                var accountMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { accountMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(accounts.firstOrNull { it.id == accountId }?.name ?: "انتخاب حساب") }
                    DropdownMenu(expanded = accountMenu, onDismissRequest = { accountMenu = false }) { accounts.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { accountId = a.id; accountMenu = false }) } }
                }
                if (type == "TRANSFER") {
                    Text("حساب مقصد", style = MaterialTheme.typography.labelMedium)
                    var targetMenu by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { targetMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(accounts.firstOrNull { it.id == targetAccountId }?.name ?: "انتخاب حساب مقصد") }
                        DropdownMenu(expanded = targetMenu, onDismissRequest = { targetMenu = false }) {
                            accounts.filter { it.id != accountId && it.currency == selectedAccount?.currency }.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { targetAccountId = a.id; targetMenu = false }) }
                        }
                    }
                }
                Text("دسته‌بندی", style = MaterialTheme.typography.labelMedium)
                var categoryMenu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { categoryMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(category?.name ?: "انتخاب دسته") }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) { categories.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { categoryId = c.id; categoryMenu = false }) } }
                }
                OutlinedTextField(note, { note = it }, label = { Text("توضیحات (اختیاری)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { val value = amount.toLongOrNull(); val target = if (type == "TRANSFER") targetAccountId.takeIf { it > 0 } else null; if (value != null && value > 0 && accountId > 0 && category != null) onSave(type, value, accountId, category, note, target) }, enabled = amount.toLongOrNull()?.let { it > 0 } == true && accounts.isNotEmpty() && category != null && (type != "TRANSFER" || (targetAccountId > 0 && targetAccountId != accountId && accounts.any { it.id == targetAccountId && it.currency == accounts.firstOrNull { a -> a.id == accountId }?.currency }))) { Text("ثبت") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun AccountDialog(onDismiss: () -> Unit, onSave: (String, String, Long, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("0") }
    var currency by remember { mutableStateOf("IRR") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("افزودن حساب") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("نام حساب") }, singleLine = true)
            OutlinedTextField(bank, { bank = it }, label = { Text("شناسه بانک (اختیاری؛ مثل melli)") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("IRR", "USD", "EUR").forEach { code -> FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(code) }) }
            }
            OutlinedTextField(opening, { opening = it.filter(Char::isDigit) }, label = { Text("موجودی اولیه (${if (currency == "IRR") "تومان" else currency})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        }
    }, confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim(), bank.trim(), opening.toLongOrNull() ?: 0, currency) }, enabled = name.isNotBlank()) { Text("ذخیره") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } })
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

private fun money(value: Long): String = NumberFormat.getNumberInstance(Locale("fa", "IR")).format(value)
