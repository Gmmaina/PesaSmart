# PesaSmart

PesaSmart is a personal finance tracker built specifically for the Kenyan context. It helps you keep track of your spending by automatically reading and organizing transaction messages from M-Pesa and various local banks. The core philosophy of the app is privacy; it is designed to be completely offline and secure, ensuring that your financial data never leaves your phone.

## Key Features

The app automates the tedious parts of expense tracking while keeping you in control of your data:

* **Automatic Transaction Tracking**: It uses specialized patterns to detect and parse SMS notifications from M-Pesa (including Paybills, Buy Goods, and Airtime), Equity Bank, KCB, and NCBA.
* **Simple Dashboard**: Provides a clear view of your net balance and a breakdown of what you've received versus what you've spent.
* **Budgeting**: You can set monthly limits for different spending categories and get notified when you're getting close to your limit.
* **Privacy and Security**: All data is stored in an encrypted database on your device. There is no internet permission, so it is impossible for the app to send your data anywhere. You can also lock the app using a PIN or your phone's biometric sensors.
* **Data Portability**: Even though it's offline, you can export your transaction history to CSV or PDF if you need to use it elsewhere.
* **Insights**: Simple, local analysis of your spending habits to help you understand where your money goes.

## How it Works

The project is built using modern Android standards to ensure it's fast and reliable:

* **UI**: Built entirely with Jetpack Compose for a smooth, modern interface.
* **Storage**: Uses a Room database encrypted with AES-256 via SQLCipher.
* **Background Processing**: Uses WorkManager to look for new transaction messages even when the app isn't open.
* **Dependency Injection**: Uses Hilt to keep the code clean and maintainable.

## SMS Support

Currently, the app has specialized support for:

* **M-Pesa**: Handles almost all transaction types including person-to-person transfers, merchant payments, airtime, and withdrawals.
* **Local Banks**: Includes specific parsers for Equity Bank, KCB, and NCBA Bank alerts.
* **Generic Support**: A fallback system picks up other bank messages that use standard KES/KSh formatting.

## Setup and Development

If you want to build the project yourself:

1. Clone the repository: `git clone https://github.com/Gmmaina/PesaSmart.git`
2. Open it in a recent version of Android Studio.
3. Build the project using the included Gradle wrapper: `./gradlew assembleDebug`

## A Note on Security

PesaSmart takes a "zero trust" approach to privacy. We intentionally did not include the internet permission in the manifest, which means the Android OS prevents the app from making any network calls. The encryption key for your data is stored in the hardware-backed Android Keystore, making it extremely difficult for other apps or users to access your financial information.

Built for Kenya.
