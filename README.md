# PesaSmart 🇰🇪

**A secure, offline-first personal finance tracker for Kenyan users.**

PesaSmart automatically reads M-Pesa and bank SMS messages to track your financial transactions, giving you clear spending insights — all without ever sending your data to a server.

---

## 🚀 Features

- 📩 **Automatic SMS Parsing**: Real-time detection of M-Pesa, Equity Bank, KCB, and NCBA transactions using advanced regex patterns.
- 📊 **Smart Dashboard**: Instantly view your net balance, income vs. expenses, and recent activities.
- 🎯 **Budget Management**: Set monthly limits per category and receive alerts when approaching or exceeding them.
- 🔐 **Privacy First**: 
    - **100% Offline**: No internet permission requested. Your data never leaves your device.
    - **Encrypted Database**: Uses SQLCipher with AES-256 encryption.
    - **App Lock**: Protect your financial data with a PIN or biometric (Fingerprint/Face) authentication.
- 📤 **Export & Reports**: Generate and share CSV or PDF reports of your transactions.
- 💡 **Insights**: AI-driven (local) insights into your spending habits and trends.

---

## 🏗 Architecture

The project follows modern Android development best practices with a clean, modular architecture:

- **UI**: Jetpack Compose with MVVM pattern.
- **Domain**: Pure Kotlin business logic, including models, repository interfaces, and use cases.
- **Data**: Room persistence with SQLCipher for encryption, SMS parsers, and repository implementations.
- **Dependency Injection**: Hilt for robust and testable dependency management.
- **Background Work**: WorkManager handles periodic SMS synchronization and budget monitoring.

```text
app/src/main/java/ke/pesasmart/app/
├── data/           # Repositories, DAO, Entities, SMS Parsers
├── di/             # Hilt Modules
├── domain/         # Models, Repository Interfaces, Use Cases
├── navigation/     # Compose Navigation Graph
├── security/       # Encryption & App Lock logic
├── ui/             # Compose Screens & ViewModels
└── worker/         # Background Workers
```

---

## 🛠 Tech Stack

- **UI**: Jetpack Compose
- **Database**: Room + SQLCipher (AES-256)
- **DI**: Hilt
- **Async**: Kotlin Coroutines & Flow
- **Background**: WorkManager
- **Preferences**: DataStore
- **Security**: Biometric API & Android Keystore

---

## 🧪 SMS Parsing Coverage

| Provider | Parsing Support |
| :--- | :--- |
| **M-Pesa** | Sent, Received, Paybill, Till, Airtime, Withdrawals |
| **Equity Bank** | Debit & Credit notifications |
| **KCB Bank** | Debit & Credit notifications |
| **NCBA Bank** | Basic transaction alerts |
| **Generic** | Fallback for other banks based on KES/KSh keywords |

---

## 🛠 Setup & Build

1. **Clone the repository**:
   ```bash
   git clone https://github.com/gideon/PesaSmart.git
   ```
2. **Open in Android Studio**: Use Ladybug (2024.2.1) or newer.
3. **Build**:
   ```bash
   ./gradlew assembleDebug
   ```
4. **Run Tests**:
   ```bash
   ./gradlew test
   ```

---

## 🛡 Security Design

PesaSmart is built with a "Zero Trust" approach to your financial privacy:
- **No Internet Permission**: Enforced by the Android system.
- **Deterministic Key Derivation**: The database passphrase is derived from a 128-bit AES key securely stored in the Android Keystore.
- **Randomized Encryption Disabled for ECB**: Optimized for deterministic database key derivation while maintaining high security.
- **Secure Screens**: Screenshots are disabled in production builds to prevent accidental data leaks.

---

Built with ❤️ for Kenya.
