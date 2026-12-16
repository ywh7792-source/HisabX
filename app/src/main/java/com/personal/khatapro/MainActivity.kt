package com.personal.khatapro

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

data class Transaction(
    val id: String = UUID.randomUUID().toString(),
    val amount: Double,
    val isReceipt: Boolean,
    val note: String,
    val date: String
)

data class Customer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String,
    val photoPath: String? = null,
    val transactions: List<Transaction> = emptyList()
) {
    val netBalance: Double
        get() = transactions.sumOf { tx -> if (!tx.isReceipt) tx.amount else -tx.amount }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF0F4C81),
                    secondary = Color(0xFF10B981),
                    background = Color(0xFFF3F6FA)
                )
            ) {
                KhataProApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhataProApp() {
    val context = LocalContext.current
    var customers by remember { mutableStateOf(loadCustomers(context)) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var showAddCustomerDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }

    fun updateCustomers(newList: List<Customer>) {
        customers = newList
        saveCustomers(context, newList)
    }

    val selectedCustomer = customers.find { cust -> cust.id == selectedCustomerId }

    if (selectedCustomer != null) {
        CustomerDetailScreen(
            customer = selectedCustomer,
            onBack = { selectedCustomerId = null },
            onAddTransaction = { amount, isReceipt, note ->
                val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                val newTx = Transaction(
                    amount = amount,
                    isReceipt = isReceipt,
                    note = note,
                    date = sdf.format(Date())
                )
                val updated = customers.map { cust ->
                    if (cust.id == selectedCustomer.id) {
                        cust.copy(transactions = listOf(newTx) + cust.transactions)
                    } else cust
                }
                updateCustomers(updated)
            },
            onDeleteCustomer = {
                updateCustomers(customers.filter { cust -> cust.id != selectedCustomer.id })
                selectedCustomerId = null
            }
        )
    } else {
        val totalGet = customers.filter { cust -> cust.netBalance > 0 }.sumOf { cust -> cust.netBalance }
        val totalGive = customers.filter { cust -> cust.netBalance < 0 }.sumOf { cust -> -cust.netBalance }
        val netTotal = totalGet - totalGive

        val filteredList = customers.filter { cust ->
            val matchesSearch = cust.name.contains(searchQuery, ignoreCase = true) ||
                    cust.phone.contains(searchQuery)
            val matchesFilter = when (filterMode) {
                "GET" -> cust.netBalance > 0
                "GIVE" -> cust.netBalance < 0
                else -> true
            }
            matchesSearch && matchesFilter
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Khata Pro",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0F4C81))
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showAddCustomerDialog = true },
                    containerColor = Color(0xFF0F4C81),
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                    text = { Text(text = "নতুন কাস্টমার", fontWeight = FontWeight.Bold) }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF3F6FA))
                    .padding(padding)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0F4C81), Color(0xFF1E6BB8))
                            ),
                            shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                        )
                        .padding(16.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(text = "মোট পাবো (Receivable)", fontSize = 12.sp, color = Color.Gray)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "₹ ${String.format("%.0f", totalGet)}",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF10B981)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(45.dp)
                                        .background(Color.LightGray)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(text = "মোট দিতে হবে (Payable)", fontSize = 12.sp, color = Color.Gray)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "₹ ${String.format("%.0f", totalGive)}",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEF4444)
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "নিট ব্যালেন্স (Net Balance):", fontSize = 13.sp, fontWeight = FontWeight.Medium)
