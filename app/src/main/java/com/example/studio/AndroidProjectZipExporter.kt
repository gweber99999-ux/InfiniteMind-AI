package com.example.studio

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.StudioProjectEntity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object AndroidProjectZipExporter {

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return cleaned.ifBlank { "unlimit_project" }.take(32)
    }

    fun writeAndroidProjectZip(
        project: StudioProjectEntity,
        resolvedHtml: String,
        outputStream: OutputStream
    ) {
        val safeTitle = project.title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .ifBlank { "UnlimitApp" }

        val slug = sanitizeFileName(project.title)
        val applicationId = "com.unlimit.generated.$slug"

        ZipOutputStream(outputStream).use { zip ->
            fun addTextEntry(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            addTextEntry(
                "settings.gradle.kts",
                """
                pluginManagement {
                    repositories {
                        google()
                        mavenCentral()
                        gradlePluginPortal()
                    }
                }
                dependencyResolutionManagement {
                    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                    repositories {
                        google()
                        mavenCentral()
                    }
                }
                rootProject.name = "$safeTitle"
                include(":app")
                """.trimIndent()
            )

            addTextEntry(
                "build.gradle.kts",
                """
                plugins {
                    id("com.android.application") version "8.7.3" apply false
                    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                }
                """.trimIndent()
            )

            addTextEntry(
                "gradle.properties",
                """
                org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
                android.useAndroidX=true
                kotlin.code.style=official
                android.nonTransitiveRClass=true
                """.trimIndent()
            )

            addTextEntry(
                "app/build.gradle.kts",
                """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                }

                android {
                    namespace = "com.unlimit.generated"
                    compileSdk = 35

                    defaultConfig {
                        applicationId = "$applicationId"
                        minSdk = 24
                        targetSdk = 35
                        versionCode = 1
                        versionName = "1.0"
                    }

                    buildTypes {
                        release {
                            isMinifyEnabled = false
                        }
                    }
                    compileOptions {
                        sourceCompatibility = JavaVersion.VERSION_17
                        targetCompatibility = JavaVersion.VERSION_17
                    }
                    kotlinOptions {
                        jvmTarget = "17"
                    }
                }

                dependencies {
                    implementation("androidx.core:core-ktx:1.15.0")
                    implementation("androidx.activity:activity-ktx:1.9.3")
                }
                """.trimIndent()
            )

            addTextEntry(
                "app/src/main/AndroidManifest.xml",
                """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                    <application
                        android:allowBackup="true"
                        android:label="@string/app_name"
                        android:supportsRtl="true"
                        android:theme="@android:style/Theme.DeviceDefault.NoActionBar">
                        <activity
                            android:name=".MainActivity"
                            android:exported="true"
                            android:configChanges="orientation|screenSize|keyboardHidden">
                            <intent-filter>
                                <action android:name="android.intent.action.MAIN" />
                                <category android:name="android.intent.category.LAUNCHER" />
                            </intent-filter>
                        </activity>
                    </application>
                </manifest>
                """.trimIndent()
            )

            addTextEntry(
                "app/src/main/res/values/strings.xml",
                """
                <resources>
                    <string name="app_name">$safeTitle</string>
                </resources>
                """.trimIndent()
            )

            addTextEntry(
                "app/src/main/java/com/unlimit/generated/MainActivity.kt",
                """
                package com.unlimit.generated

                import android.annotation.SuppressLint
                import android.graphics.Color
                import android.os.Bundle
                import android.webkit.WebChromeClient
                import android.webkit.WebSettings
                import android.webkit.WebView
                import android.webkit.WebViewClient
                import androidx.activity.ComponentActivity
                import androidx.activity.OnBackPressedCallback
                import androidx.activity.enableEdgeToEdge

                class MainActivity : ComponentActivity() {
                    private lateinit var webView: WebView

                    @SuppressLint("SetJavaScriptEnabled")
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        enableEdgeToEdge()

                        webView = WebView(this).apply {
                            setBackgroundColor(Color.parseColor("#090608"))
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                            webViewClient = WebViewClient()
                            webChromeClient = WebChromeClient()
                            loadUrl("file:///android_asset/index.html")
                        }

                        setContentView(webView)

                        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                            override fun handleOnBackPressed() {
                                if (webView.canGoBack()) {
                                    webView.goBack()
                                } else {
                                    finish()
                                }
                            }
                        })
                    }

                    override fun onDestroy() {
                        webView.destroy()
                        super.onDestroy()
                    }
                }
                """.trimIndent()
            )

            addTextEntry("app/src/main/assets/index.html", resolvedHtml)

            if (!project.composeCode.isNullOrBlank()) {
                addTextEntry(
                    "app/src/main/java/com/unlimit/generated/NativeComposeReference.kt",
                    project.composeCode
                )
            }

            addTextEntry(
                "README_APK_BAUEN.txt",
                """
                =====================================================
                $safeTitle — Exportiertes Android-Projekt (UnlimitAI)
                =====================================================

                Typ: ${project.kind}
                Beschreibung: ${project.description}
                Steuerung: ${project.controlsHint}

                So baust du daraus eine installierbare .APK-Datei:
                1. Entpacke diese ZIP-Datei auf deinem PC / Mac.
                2. Öffne den entpackten Ordner in Android Studio.
                3. Wähle im Menü: Build -> Build Bundle(s) / APK(s) -> Build APK(s).
                4. Oder führe im Terminal im Projektordner aus:
                   gradle assembleDebug
                5. Die fertige APK liegt danach unter:
                   app/build/outputs/apk/debug/app-debug.apk

                Alternativ kannst du die enthaltene Datei
                app/src/main/assets/index.html
                direkt in jedem Browser auf Handy oder PC öffnen!
                """.trimIndent()
            )
        }
    }

    fun buildShareHtmlIntent(
        context: Context,
        project: StudioProjectEntity,
        resolvedHtml: String
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "${sanitizeFileName(project.title)}.html")
        file.writeText(resolvedHtml, StandardCharsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, project.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildShareZipIntent(
        context: Context,
        project: StudioProjectEntity,
        resolvedHtml: String
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "${sanitizeFileName(project.title)}_android_project.zip")
        FileOutputStream(file).use { out ->
            writeAndroidProjectZip(project, resolvedHtml, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${project.title} (Android Studio APK-Projekt)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
