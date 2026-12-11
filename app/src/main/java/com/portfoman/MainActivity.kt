package com.portfoman



import android.Manifest

import android.content.pm.PackageManager

import android.os.Bundle

import android.widget.Toast

import androidx.activity.ComponentActivity

import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.activity.compose.setContent

import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.background

import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.lazy.LazyColumn

import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.text.KeyboardOptions

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.*

import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.platform.LocalLayoutDirection

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.input.KeyboardType

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.unit.LayoutDirection

import androidx.compose.ui.unit.dp

import androidx.core.content.ContextCompat

import com.portfoman.data.AccountEntity

import com.portfoman.data.AppDatabase

import com.portfoman.data.CategoryEntity

import com.portfoman.data.TransactionEntity

import com.portfoman.sms.SmsInboxImporter

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.launch

import kotlinx.coroutines.withContext

import java.text.NumberFormat

import java.text.SimpleDateFormat

import java.util.*



class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        val db = AppDatabase.getInstance(applicationContext)

        setContent {

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {

                MaterialTheme(

                    colorScheme = lightColorScheme(

                        primary = Color(0xFF1565C0),

                        secondary = Color(0xFF00897B),

                        background = Color(0xFFF5F7FA),

                        surface = Color.White

                    )

                ) {

                    PortfoManApp(db)

                }

            }

        }

    }

}



@OptIn(ExperimentalMaterial3Api::class)

@Composable

fun PortfoManApp(db: AppDatabase) {

    val context = LocalContext.current

    val scope = rememberCoroutineScope()

    val dao = remember { db.financeDao() }



    val accounts by dao.observeAccounts().collectAsState(initial = emptyList())

    val transactions by dao.observeTransactions().collectAsState(initial = emptyList())

    val categories by dao.observeCategories().collectAsState(initial = emptyList())



    var selectedTab by remember { mutableIntStateOf(0) }

    var showTransactionDialog by remember { mutableStateOf(false) }

    var showAccountDialog by remember { mutableStateOf(false) }

    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }



    val smsPermissionLauncher = rememberLauncherForActivityResult(

        ActivityResultContracts.RequestMultiplePermissions()

    ) { permissions ->

        val granted = permissions[Manifest.permission.READ_SMS] == true

        if (granted) {

            scope.launch {

                val count = withContext(Dispatchers.IO) {

                    SmsInboxImporter(context, db).importRecent()

                }

                Toast.makeText(context, "$count تراکنش جدید از پیامک‌ها ثبت شد", Toast.LENGTH_SHORT).show()

            }

        } else {

            Toast.makeText(context, "مجوز خواندن پیامک داده نشد", Toast.LENGTH_SHORT).show()

        }

    }



    LaunchedEffect(Unit) {

        withContext(Dispatchers.IO) {

            if (dao.getCategoryCount() == 0) {

                dao.insertCategory(CategoryEntity(name = "خوراک و رستوران", type = "EXPENSE", colorHex = "#E53935"))

                dao.insertCategory(CategoryEntity(name = "حمل و نقل", type = "EXPENSE", colorHex = "#FB8C00"))

                dao.insertCategory(CategoryEntity(name = "قبوض و شارژ", type = "EXPENSE", colorHex = "#8E24AA"))

                dao.insertCategory(CategoryEntity(name = "خرید روزمره", type = "EXPENSE", colorHex = "#3949AB"))

                dao.insertCategory(CategoryEntity(name = "حقوق و دستمزد", type = "INCOME", colorHex = "#43A047"))

                dao.insertCategory(CategoryEntity(name = "سایر واریزی‌ها", type = "INCOME", colorHex = "#00897B"))

            }

            if (dao.getAccountCount() == 0) {

                dao.insertAccount(AccountEntity(name = "حساب اصلی / کیف پول", bankName = "عمومی", cardLast4 = "", initialBalance = 0.0))

            }

        }

    }



    Scaffold(

        topBar = {

            TopAppBar(

                title = { Text("پرتفومن — مدیریت مالی شخصی", fontWeight = FontWeight.Bold) },

                actions = {

                    IconButton(onClick = {

                        val hasReadSms = ContextCompat.checkSelfPermission(

                            context,

                            Manifest.permission.READ_SMS

                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasReadSms) {

                            scope.launch {

                                val count = withContext(Dispatchers.IO) {

                                    SmsInboxImporter(context, db).importRecent()

                                }

                                Toast.makeText(context, "$count تراکنش جدید از پیامک‌ها ثبت شد", Toast.LENGTH_SHORT).show()

                            }

                        } else {

                            smsPermissionLauncher.launch(

                                arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)

                            )

                        }

                    }) {

                        Icon(Icons.Default.Sms, contentDescription = "دریافت از پیامک")

                    }

                }

            )

        },

        floatingActionButton = {

            if (selectedTab == 0 || selectedTab == 1) {

                FloatingActionButton(

                    onClick = {

                        editingTransaction = null

                        showTransactionDialog = true

                    },

                    containerColor = MaterialTheme.colorScheme.primary

                ) {

                    Icon(Icons.Default.Add, contentDescription = "ثبت تراکنش", tint = Color.White)

                }

            } else if (selectedTab == 2) {

                FloatingActionButton(

                    onClick = { showAccountDialog = true },

                    containerColor = MaterialTheme.colorScheme.secondary

                ) {

                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = "افزودن حساب", tint = Color.White)

                }

            }

        },

        bottomBar = {

            NavigationBar {

                NavigationBarItem(

                    selected = selectedTab == 0,

                    onClick = { selectedTab = 0 },

                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },

                    label = { Text("داشبورد") }

                )

                NavigationBarItem(

                    selected = selectedTab == 1,

                    onClick = { selectedTab = 1 },

                    icon = { Icon(Icons.Default.List, contentDescription = null) },

                    label = { Text("تراکنش‌ها") }

                )

                NavigationBarItem(

                    selected = selectedTab == 2,

                    onClick = { selectedTab = 2 },

                    icon = { Icon(Icons.Default.AccountBalance, contentDescription = null) },

                    label = { Text("حساب‌ها") }

                )

            }

        }

    ) { padding ->

        Box(modifier = Modifier.padding(padding).fillMaxSize()) {

            when (selectedTab) {

                0 -> DashboardScreen(

                    accounts = accounts,

                    transactions = transactions,

                    categories = categories,

                    onEditTransaction = {

                        editingTransaction = it

                        showTransactionDialog = true

                    }

                )

                1 -> TransactionsScreen(

                    transactions = transactions,

                    accounts = accounts,

                    categories = categories,

                    onEdit = {

                        editingTransaction = it

                        showTransactionDialog = true

                    },

                    onDelete = { tx ->

                        scope.launch(Dispatchers.IO) { dao.deleteTransaction(tx) }

                    }

                )

                2 -> AccountsScreen(

                    accounts = accounts,

                    transactions = transactions,

                    onDeleteAccount = { acc ->

                        scope.launch(Dispatchers.IO) { dao.deleteAccount(acc) }

                    }

                )

            }

        }

    }



    if (showTransactionDialog) {

        TransactionDialog(

            initial = editingTransaction,

            accounts = accounts,

            categories = categories,

            onDismiss = { showTransactionDialog = false },

            onSave = { tx: TransactionEntity, _: CategoryEntity? ->

                scope.launch(Dispatchers.IO) {

                    if (tx.id == 0L) dao.insertTransaction(tx) else dao.updateTransaction(tx)

                }

                showTransactionDialog = false

            }

        )

    }



    if (showAccountDialog) {

        AccountDialog(

            onDismiss = { showAccountDialog = false },

            onSave = { account ->

                scope.launch(Dispatchers.IO) { dao.insertAccount(account) }

                showAccountDialog = false

            }

        )

    }

}



@Composable

fun DashboardScreen(

    accounts: List<AccountEntity>,

    transactions: List<TransactionEntity>,

    categories: List<CategoryEntity>,

    onEditTransaction: (TransactionEntity) -> Unit

) {

    val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }

    val totalExpense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }

    val initialTotal = accounts.sumOf { it.initialBalance }

    val netBalance = initialTotal + totalIncome - totalExpense



    LazyColumn(

        modifier = Modifier.fillMaxSize().padding(16.dp),

        verticalArrangement = Arrangement.spacedBy(12.dp)

    ) {

        item {

            Card(

                modifier = Modifier.fillMaxWidth(),

                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),

                shape = RoundedCornerShape(16.dp)

            ) {

                Column(modifier = Modifier.padding(20.dp)) {

                    Text("موجودی کل", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)

                    Spacer(Modifier.height(6.dp))

                    Text(

                        "${formatCurrency(netBalance)} تومان",

                        color = Color.White,

                        style = MaterialTheme.typography.headlineMedium,

                        fontWeight = FontWeight.Bold

                    )

                    Spacer(Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {

                        Column {

                            Text("کل واریز", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)

                            Text("+${formatCurrency(totalIncome)}", color = Color(0xFFA5D6A7), fontWeight = FontWeight.Bold)

                        }

                        Column {

                            Text("کل برداشت", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)

                            Text("-${formatCurrency(totalExpense)}", color = Color(0xFFEF9A9A), fontWeight = FontWeight.Bold)

                        }

                    }

                }

            }

        }



        item {

            Text("تراکنش‌های اخیر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        }



        if (transactions.isEmpty()) {

            item {

                Text("هنوز تراکنشی ثبت نشده است.", color = Color.Gray, modifier = Modifier.padding(vertical = 24.dp))

            }

        } else {

            items(transactions.take(10), key = { it.id }) { tx ->

                TransactionRow(

                    tx = tx,

                    accountName = accounts.find { it.id == tx.accountId }?.name ?: "نامشخص",

                    category = categories.find { it.id == tx.categoryId },

                    onClick = { onEditTransaction(tx) }

                )

            }

        }

    }

}



@Composable

fun TransactionsScreen(

    transactions: List<TransactionEntity>,

    accounts: List<AccountEntity>,

    categories: List<CategoryEntity>,

    onEdit: (TransactionEntity) -> Unit,

    onDelete: (TransactionEntity) -> Unit

) {

    LazyColumn(

        modifier = Modifier.fillMaxSize().padding(16.dp),

        verticalArrangement = Arrangement.spacedBy(8.dp)

    ) {

        items(transactions, key = { it.id }) { tx ->

            TransactionRow(

                tx = tx,

                accountName = accounts.find { it.id == tx.accountId }?.name ?: "نامشخص",

                category = categories.find { it.id == tx.categoryId },

                onClick = { onEdit(tx) },

                onDelete = { onDelete(tx) }

            )

        }

    }

}



@Composable

fun AccountsScreen(

    accounts: List<AccountEntity>,

    transactions: List<TransactionEntity>,

    onDeleteAccount: (AccountEntity) -> Unit

) {

    LazyColumn(

        modifier = Modifier.fillMaxSize().padding(16.dp),

        verticalArrangement = Arrangement.spacedBy(10.dp)

    ) {

        items(accounts, key = { it.id }) { acc ->

            val accIncome = transactions.filter { it.accountId == acc.id && it.type == "INCOME" }.sumOf { it.amount }

            val accExpense = transactions.filter { it.accountId == acc.id && it.type == "EXPENSE" }.sumOf { it.amount }

            val balance = acc.initialBalance + accIncome - accExpense



            Card(

                modifier = Modifier.fillMaxWidth(),

                shape = RoundedCornerShape(12.dp),

                colors = CardDefaults.cardColors(containerColor = Color.White)

            ) {

                Row(

                    modifier = Modifier.padding(16.dp).fillMaxWidth(),

                    horizontalArrangement = Arrangement.SpaceBetween,

                    verticalAlignment = Alignment.CenterVertically

                ) {

                    Column {

                        Text(acc.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)

                        if (acc.bankName.isNotBlank() || acc.cardLast4.isNotBlank()) {

                            Text(

                                "${acc.bankName} ${if (acc.cardLast4.isNotBlank()) "— ****${acc.cardLast4}" else ""}",

                                style = MaterialTheme.typography.bodySmall,

                                color = Color.Gray

                            )

                        }

                        Spacer(Modifier.height(4.dp))

                        Text(

                            "موجودی: ${formatCurrency(balance)} تومان",

                            color = MaterialTheme.colorScheme.primary,

                            fontWeight = FontWeight.SemiBold

                        )

                    }

                    IconButton(onClick = { onDeleteAccount(acc) }) {

                        Icon(Icons.Default.Delete, contentDescription = "حذف حساب", tint = Color.Red)

                    }

                }

            }

        }

    }

}



@Composable

fun TransactionRow(

    tx: TransactionEntity,

    accountName: String,

    category: CategoryEntity?,

    onClick: () -> Unit,

    onDelete: (() -> Unit)? = null

) {

    val isIncome = tx.type == "INCOME"

    val amountColor = if (isIncome) Color(0xFF2E7D32) else Color(0xFFC62828)



    Card(

        modifier = Modifier.fillMaxWidth().clickable { onClick() },

        shape = RoundedCornerShape(12.dp),

        colors = CardDefaults.cardColors(containerColor = Color.White)

    ) {

        Row(

            modifier = Modifier.padding(12.dp).fillMaxWidth(),

            verticalAlignment = Alignment.CenterVertically,

            horizontalArrangement = Arrangement.SpaceBetween

        ) {

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {

                Box(

                    modifier = Modifier.size(40.dp).clip(CircleShape).background(amountColor.copy(alpha = 0.12f)),

                    contentAlignment = Alignment.Center

                ) {

                    Icon(

                        imageVector = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,

                        contentDescription = null,

                        tint = amountColor

                    )

                }

                Spacer(Modifier.width(12.dp))

                Column {

                    Text(

                        text = tx.title.ifBlank { category?.name ?: "تراکنش" },

                        fontWeight = FontWeight.Bold,

                        maxLines = 1,

                        overflow = TextOverflow.Ellipsis

                    )

                    Text(

                        text = "$accountName • ${formatDate(tx.timestamp)}",

                        style = MaterialTheme.typography.bodySmall,

                        color = Color.Gray

                    )

                }

            }

            Row(verticalAlignment = Alignment.CenterVertically) {

                Text(

                    text = "${if (isIncome) "+" else "-"}${formatCurrency(tx.amount)}",

                    color = amountColor,

                    fontWeight = FontWeight.Bold

                )

                if (onDelete != null) {

                    IconButton(onClick = onDelete) {

                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف", tint = Color.Gray)

                    }

                }

            }

        }

    }

}



@OptIn(ExperimentalMaterial3Api::class)

@Composable

fun TransactionDialog(

    initial: TransactionEntity?,

    accounts: List<AccountEntity>,

    categories: List<CategoryEntity>,

    onDismiss: () -> Unit,

    onSave: (TransactionEntity, CategoryEntity?) -> Unit

) {

    var title by remember { mutableStateOf(initial?.title ?: "") }

    var amountText by remember { mutableStateOf(initial?.amount?.toLong()?.toString() ?: "") }

    var type by remember { mutableStateOf(initial?.type ?: "EXPENSE") }

    var selectedAccountId by remember { mutableLongStateOf(initial?.accountId ?: accounts.firstOrNull()?.id ?: 1L) }

    var selectedCategoryId by remember { mutableStateOf(initial?.categoryId) }

    var note by remember { mutableStateOf(initial?.note ?: "") }



    val filteredCategories = categories.filter { it.type == type }



    AlertDialog(

        onDismissRequest = onDismiss,

        title = { Text(if (initial == null) "ثبت تراکنش جدید" else "ویرایش تراکنش") },

        text = {

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {

                    FilterChip(

                        selected = type == "EXPENSE",

                        onClick = { type = "EXPENSE"; selectedCategoryId = null },

                        label = { Text("برداشت (هزینه)") }

                    )

                    FilterChip(

                        selected = type == "INCOME",

                        onClick = { type = "INCOME"; selectedCategoryId = null },

                        label = { Text("واریز (درآمد)") }

                    )

                }



                OutlinedTextField(

                    value = amountText,

                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },

                    label = { Text("مبلغ (تومان)") },

                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),

                    singleLine = true,

                    modifier = Modifier.fillMaxWidth()

                )



                OutlinedTextField(

                    value = title,

                    onValueChange = { title = it },

                    label = { Text("عنوان تراکنش") },

                    singleLine = true,

                    modifier = Modifier.fillMaxWidth()

                )



                if (accounts.isNotEmpty()) {

                    var accExpanded by remember { mutableStateOf(false) }

                    val currentAcc = accounts.find { it.id == selectedAccountId } ?: accounts.first()

                    ExposedDropdownMenuBox(expanded = accExpanded, onExpandedChange = { accExpanded = it }) {

                        OutlinedTextField(

                            value = currentAcc.name,

                            onValueChange = {},

                            readOnly = true,

                            label = { Text("حساب") },

                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accExpanded) },

                            modifier = Modifier.menuAnchor().fillMaxWidth()

                        )

                        ExposedDropdownMenu(expanded = accExpanded, onDismissRequest = { accExpanded = false }) {

                            accounts.forEach { acc ->

                                DropdownMenuItem(

                                    text = { Text(acc.name) },

                                    onClick = {

                                        selectedAccountId = acc.id

                                        accExpanded = false

                                    }

                                )

                            }

                        }

                    }

                }



                if (filteredCategories.isNotEmpty()) {

                    var catExpanded by remember { mutableStateOf(false) }

                    val currentCat = filteredCategories.find { it.id == selectedCategoryId }

                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {

                        OutlinedTextField(

                            value = currentCat?.name ?: "انتخاب دسته‌بندی",

                            onValueChange = {},

                            readOnly = true,

                            label = { Text("دسته‌بندی") },

                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },

                            modifier = Modifier.menuAnchor().fillMaxWidth()

                        )

                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {

                            filteredCategories.forEach { cat ->

                                DropdownMenuItem(

                                    text = { Text(cat.name) },

                                    onClick = {

                                        selectedCategoryId = cat.id

                                        catExpanded = false

                                    }

                                )

                            }

                        }

                    }

                }



                OutlinedTextField(

                    value = note,

                    onValueChange = { note = it },

                    label = { Text("توضیحات (اختیاری)") },

                    modifier = Modifier.fillMaxWidth()

                )

            }

        },

        confirmButton = {

            Button(onClick = {

                val amount = amountText.toDoubleOrNull() ?: 0.0

                if (amount > 0) {

                    val chosenCategory = categories.find { it.id == selectedCategoryId }

                    val tx = TransactionEntity(

                        id = initial?.id ?: 0L,

                        accountId = selectedAccountId,

                        categoryId = selectedCategoryId,

                        type = type,

                        amount = amount,

                        title = title.ifBlank { chosenCategory?.name ?: "تراکنش" },

                        note = note,

                        timestamp = initial?.timestamp ?: System.currentTimeMillis()

                    )

                    onSave(tx, chosenCategory)

                }

            }) {

                Text("ذخیره")

            }

        },

        dismissButton = {

            TextButton(onClick = onDismiss) {

                Text("انصراف")

            }

        }

    )

}



@Composable

fun AccountDialog(

    onDismiss: () -> Unit,

    onSave: (AccountEntity) -> Unit

) {

    var name by remember { mutableStateOf("") }

    var bankName by remember { mutableStateOf("") }

    var cardLast4 by remember { mutableStateOf("") }

    var balanceText by remember { mutableStateOf("") }



    AlertDialog(

        onDismissRequest = onDismiss,

        title = { Text("افزودن حساب جدید") },

        text = {

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                OutlinedTextField(

                    value = name,

                    onValueChange = { name = it },

                    label = { Text("نام حساب") },

                    singleLine = true,

                    modifier = Modifier.fillMaxWidth()

                )

                OutlinedTextField(

                    value = bankName,

                    onValueChange = { bankName = it },

                    label = { Text("نام بانک") },

                    singleLine = true,

                    modifier = Modifier.fillMaxWidth()

                )

                OutlinedTextField(

                    value = cardLast4,

                    onValueChange = { if (it.length <= 4) cardLast4 = it.filter { ch -> ch.isDigit() } },

                    label = { Text("۴ رقم آخر کارت (اختیاری)") },

                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),

                    singleLine = true,

                    modifier = Modifier.fillMaxWidth()

                )

                OutlinedTextField(

                    value = balanceText,

                    onValueChange = { balanceText = it.filter { ch -> ch.isDigit() } },

                    label = { Text("موجودی اولیه (تومان)") },

                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),

                    singleLine = true,

                    modifier = Modifier.fillMaxWidth()

                )

            }

        },

        confirmButton = {

            Button(onClick = {

                if (name.isNotBlank()) {

                    onSave(

                        AccountEntity(

                            name = name.trim(),

                            bankName = bankName.trim(),

                            cardLast4 = cardLast4,

                            initialBalance = balanceText.toDoubleOrNull() ?: 0.0

                        )

                    )

                }

            }) {

                Text("ثبت حساب")

            }

        },

        dismissButton = {

            TextButton(onClick = onDismiss) {

                Text("انصراف")

            }

        }

    )

}



fun formatCurrency(value: Double): String {

    return NumberFormat.getNumberInstance(Locale.US).format(value.toLong())

}



fun formatDate(timestamp: Long): String {

    return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(timestamp))

}
