package com.hazzchat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date

private val Ink = Color(0xFF101014)
private val Panel = Color(0xFF1C1C24)
private val Red = Color(0xFFE53945)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { HazzChatApp() }
    }
}

data class ChatMessage(val text: String = "", val sender: String = "", val createdAt: Date? = null)

@Composable
fun HazzChatApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var signedIn by remember { mutableStateOf(auth.currentUser != null) }
    var error by remember { mutableStateOf("") }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Red, background = Ink, surface = Panel
    )) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            if (!signedIn) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Text("HAZZ CHAT", style = MaterialTheme.typography.headlineLarge, color = Red)
                    Text("Ngobrol bareng siapa saja.", color = Color.LightGray)
                    Spacer(Modifier.height(28.dp))
                    OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(password, { password = it }, label = { Text("Kata sandi") },
                        modifier = Modifier.fillMaxWidth())
                    if (error.isNotBlank()) Text(error, color = Red)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        if (email.isBlank() || password.length < 6) {
                            error = "Masukkan email dan kata sandi minimal 6 karakter."
                        } else {
                            auth.signInWithEmailAndPassword(email.trim(), password)
                                .addOnSuccessListener { signedIn = true }
                                .addOnFailureListener {
                                    auth.createUserWithEmailAndPassword(email.trim(), password)
                                        .addOnSuccessListener { signedIn = true }
                                        .addOnFailureListener { e -> error = e.localizedMessage ?: "Gagal masuk/daftar." }
                                }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Masuk / Daftar") }
                    Text("Akun baru akan didaftarkan jika belum ada.", color = Color.Gray,
                        style = MaterialTheme.typography.bodySmall)
                }
            } else {
                ChatScreen(onLogout = { auth.signOut(); signedIn = false })
            }
        }
    }
}

@Composable
fun ChatScreen(onLogout: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }
    val user = FirebaseAuth.getInstance().currentUser
    var draft by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var sendError by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val registration = db.collection("public_room").document("general")
            .collection("messages").orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(150).addSnapshotListener { snap, e ->
                if (e == null && snap != null) messages = snap.documents.mapNotNull { it.toObject(ChatMessage::class.java) }
            }
        onDispose { registration.remove() }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Panel).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("HAZZ CHAT", color = Red, style = MaterialTheme.typography.titleLarge)
                Text(user?.email ?: "Pengguna", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onLogout) { Text("Keluar", color = Red) }
        }
        Text("Ruang obrolan umum", Modifier.padding(16.dp), color = Color.White)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
            items(messages) { msg ->
                Column(Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalAlignment = if (msg.sender == user?.email) Alignment.End else Alignment.Start) {
                    Text(msg.sender, color = Red, style = MaterialTheme.typography.labelSmall)
                    Surface(color = Panel, shape = RoundedCornerShape(14.dp)) {
                        Text(msg.text, Modifier.padding(12.dp), color = Color.White)
                    }
                }
            }
        }
        if (sendError.isNotBlank()) Text(sendError, color = Red, modifier = Modifier.padding(horizontal = 12.dp))
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("Tulis pesan...") }, maxLines = 4)
            IconButton(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty() && user != null) {
                    db.collection("public_room").document("general").collection("messages")
                        .add(mapOf("text" to text, "sender" to (user.email ?: "Pengguna"), "createdAt" to Date()))
                        .addOnFailureListener { sendError = it.localizedMessage ?: "Pesan gagal dikirim." }
                    draft = ""
                }
            }) { Icon(Icons.Default.Send, contentDescription = "Kirim", tint = Red) }
        }
    }
}
