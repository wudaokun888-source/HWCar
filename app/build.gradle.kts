import java.security.KeyStore
import java.security.MessageDigest

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}

// 发布签名：密钥不进仓库。环境变量 OPENHC_SIGNING 或 local.properties 里的 openhc.signing 指向一份配置文件
// （storeFile、storePassword、keyAlias、keyPassword）；都没有时正式包不签名，调试包照常用调试密钥。
val signingProperties: Properties? = (
    providers.environmentVariable("OPENHC_SIGNING").orNull
        ?: localProperties.getProperty("openhc.signing")
    )
    ?.takeIf { it.isNotBlank() }
    ?.let { path -> Properties().apply { file(path).inputStream().use { load(it) } } }

// 连接参数（openhc-identity.json，格式见 docs/identity.example.json）：不进仓库，构建时从本机目录打进 assets。
// 环境变量 OPENHC_IDENTITY_DIR 优先，其次 local.properties 的 openhc.identity.dir；都没有就不打包，装上后首页提示缺少。
val identityFileName = "openhc-identity.json"
val identityDir: File? = (
    providers.environmentVariable("OPENHC_IDENTITY_DIR").orNull
        ?: localProperties.getProperty("openhc.identity.dir")
    )
    ?.takeIf { it.isNotBlank() }
    ?.let { file(it) }
    ?.also { dir ->
        val names = dir.listFiles()?.map { it.name }?.sorted()
        require(names == listOf(identityFileName)) {
            "连接参数目录 $dir 里必须只有 $identityFileName（实际：$names），防止把别的私有文件打进安装包"
        }
    }

// 发布证书 DER 的 SHA-256，必须与安装包自检里的常量（Kotlin 侧 Vault.CERT_SHA256、
// 本地库 hwguard.c 的 C0）指向同一张证书。指纹本身随 APK 公开，写在构建脚本里不算泄密；
// 放在这里是为了让"换错密钥库出包"在构建期就失败，而不是装到机器上才发现自检不过、无法覆盖安装。
val publishCertSha256 = "b31b4b732cfc0fbc16595c4eec27b0e652b6329a7479ecec8c6762efe0c939e9"

fun keystoreCertSha256(props: Properties): String {
    val storeFile = file(props.getProperty("storeFile"))
    require(storeFile.isFile) { "签名配置文件里的 storeFile 不存在：$storeFile" }
    val store = KeyStore.getInstance(storeFile, props.getProperty("storePassword")!!.toCharArray())
    val cert = store.getCertificate(props.getProperty("keyAlias"))
        ?: throw GradleException("密钥库里没有别名 ${props.getProperty("keyAlias")} 的证书")
    val digest = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
    return digest.joinToString("") { "%02x".format(it) }
}

android {
    namespace = "io.github.gcbond.openhc"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.hwcar.link"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        // versionCode = 主版本 × 10000 + 次版本 × 100 + 补丁号。
        versionCode = 10401
        versionName = "1.4.1"

        // 安装包自检的本地实现，源码见 src/main/cpp。各 ABI 都编，避免影响平台层已有的 so。
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=none")
                cFlags += listOf("-O2", "-fvisibility=hidden", "-fno-exceptions")
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    ndkVersion = "27.0.12077973"

    sourceSets {
        getByName("main") {
            identityDir?.let { assets.srcDir(it) }
        }
    }

    signingConfigs {
        signingProperties?.let { props ->
            create("release") {
                // 出包前先确认这把密钥的证书就是安装包自检认的那张，否则打出来的包在真机上会判"疑似二次打包"，
                // 也无法覆盖安装旧版本。
                val actual = keystoreCertSha256(props)
                if (actual != publishCertSha256) {
                    throw GradleException(
                        "签名证书 SHA-256 与安装包自检常量不一致：\n" +
                            "  密钥库 ${props.getProperty("storeFile")} 的证书 = $actual\n" +
                            "  Vault.CERT_SHA256 / hwguard.c 的 C0   = $publishCertSha256\n" +
                            "换密钥库时三处必须一起改，否则发布包会自检不过、覆盖安装失败。",
                    )
                }
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // 发布包开混淆与资源压缩：类名、方法名、字段名全部重命名，
            // 反编译后拿到的是一堆短名，结构也不对应源码目录。保留规则见 proguard-rules.pro。
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // 界面截图回归：用 Robolectric + Roborazzi 在 JVM 上离线渲染 Compose 界面，用来核对字号、间距与命中区。
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            // BouncyCastle（core:auth 用）和 jspecify 都带了这份 OSGi 清单，打包时重名；安卓用不到 OSGi 清单。
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    // 会话编排：把四个协议层串成一次有线连接，执行器用 java.net，安卓上直接用。
    implementation(project(":core:session"))
    implementation(project(":platform"))
    // 连接状态用 StateFlow 交给界面。
    implementation(libs.kotlinx.coroutines.core)
    // 无线连接页显示配对二维码（Apache-2.0）。
    implementation(libs.zxing.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)

    // 只用于界面截图测试，不进安装包。
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    testImplementation("androidx.test.ext:junit:1.2.1")
}

// 界面截图测试：Robolectric 默认从 Maven Central 拉 android-all 运行时包，国内网络常常拉不下来。
// 设了 ROBOLECTRIC_JARS 就从本地目录取（离线模式），只在开发机上生效，不影响正常构建。
tasks.withType<Test>().configureEach {
    System.getenv("ROBOLECTRIC_JARS")?.takeIf { it.isNotBlank() }?.let { dir ->
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", dir)
    }
    systemProperty("robolectric.graphicsMode", "NATIVE")
}

// 发布包必须签名：没有 OPENHC_SIGNING / local.properties 的 openhc.signing 时，
// release 会产出未签名包，装的时候被系统直接拒（INSTALL_PARSE_FAILED_NO_CERTIFICATES），
// 或者在别处补签后与自检常量对不上。这类错误在构建期就拦下来。
gradle.taskGraph.whenReady {
    val wantsRelease = allTasks.any {
        it.project == project && (it.name == "packageRelease" || it.name == "assembleRelease" ||
            it.name == "bundleRelease" || it.name == "packageReleaseUniversalApk")
    }
    if (wantsRelease && signingProperties == null) {
        throw GradleException(
            "要出发布包，但没找到签名配置。用环境变量 OPENHC_SIGNING 或 local.properties 的 " +
                "openhc.signing 指向一份含 storeFile/storePassword/keyAlias/keyPassword 的配置文件。",
        )
    }
}
