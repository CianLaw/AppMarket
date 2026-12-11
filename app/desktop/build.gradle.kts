import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    jvmToolchain(ProjectConfig.JVM_VERSION)

    jvm("desktop")

    sourceSets {
        val desktopMain = getByName("desktopMain")
        desktopMain.dependencies {
            implementation(projects.app.shared)
            implementation(projects.domain)
            implementation(projects.data)
            implementation(libs.koin.core)
            implementation(libs.ktor.client.core)
            implementation(compose.desktop.currentOs)
            implementation(libs.jetbrains.components.resources)
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.app.market.MainKt"

        // 桌面包不是 IDE 里跑，用户装完就一直躺在那儿。JVM 默认堆按物理内存的 1/4 给，
        // Mac 上 16G 内存就是 4G 上限，一个应用商店用不着这么多。512m 够放列表和图片，
        // 真遇到大图也由 Coil 的缓存上限兜着，不会顶到 OOM。
        jvmArgs += listOf(
            "-Xmx512m",
            "-Xms96m",
            "-XX:+UseG1GC",
            "-XX:MaxMetaspaceSize=192m",
            "-XX:+UseStringDeduplication",
            "-Dfile.encoding=UTF-8",
            // macOS：菜单进系统菜单栏、外观跟随系统深浅色、Dock 里显示中文名
            "-Dapple.laf.useScreenMenuBar=true",
            "-Dapple.awt.application.appearance=system",
        )
        // -Xdock:name 只有 macOS 的 JVM 认，Linux/Windows 上会被当成未知选项直接退出
        if (System.getProperty("os.name").lowercase().contains("mac")) {
            jvmArgs += listOf("-Xdock:name=万象集")
        }

        buildTypes.release.proguard {
            optimize = false
            version.set("7.9.1")
            configurationFiles.from("proguard-rules-jvm.pro")
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = ProjectConfig.APP_NAME
            packageVersion = ProjectConfig.VERSION_NAME
        }
    }
}
