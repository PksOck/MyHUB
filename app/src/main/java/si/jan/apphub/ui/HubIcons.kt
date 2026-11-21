package si.jan.apphub.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object HubIcons {
    data class IconOption(val key: String, val label: String, val icon: ImageVector)

    val all: List<IconOption> = listOf(
        IconOption("home", "Dom / Posestvo", Icons.Rounded.Home),
        IconOption("warehouse", "Skladišče", Icons.Rounded.Inventory2),
        IconOption("wallet", "Finance", Icons.Rounded.AccountBalanceWallet),
        IconOption("stairs", "Konfigurator", Icons.Rounded.Stairs),
        IconOption("chart", "Trading", Icons.Rounded.ShowChart),
        IconOption("globe", "Web", Icons.Rounded.Public),
        IconOption("server", "NAS / Strežnik", Icons.Rounded.Dns),
        IconOption("pc", "PC", Icons.Rounded.Computer),
        IconOption("code", "Dev", Icons.Rounded.Code),
        IconOption("terminal", "Terminal", Icons.Rounded.Terminal),
        IconOption("bolt", "Hitro", Icons.Rounded.Bolt),
        IconOption("wrench", "Orodje", Icons.Rounded.Build)
    )

    val swatches: List<String> = listOf(
        "#10B981", // Emerald
        "#38BDF8", // Sky
        "#8B5CF6", // Violet
        "#F59E0B", // Amber
        "#EC4899", // Pink
        "#EF4444", // Red
        "#14B8A6", // Teal
        "#6366F1"  // Indigo
    )

    fun resolve(key: String): ImageVector =
        all.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Public

    fun parseComposeColor(hex: String, fallback: Color = Color(0xFF38BDF8)): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            fallback
        }
    }
}
