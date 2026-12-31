package com.m.netkhodro.feature.vehicles.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.utils.PersianUtils

/** Compact vehicle selector shown at the top of main screens. */
@Composable
fun VehicleHeader(
    state: MainUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicle = state.activeVehicle
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NkColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NkColors.PrimarySoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = NkColors.Primary)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (vehicle != null) vehicle.nickname else "خودرویی ثبت نشده",
                style = MaterialTheme.typography.titleMedium,
                color = NkColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (vehicle != null) {
                Text(
                    "${vehicle.brand} ${vehicle.model} • ${PersianUtils.formatKm(vehicle.currentOdometer)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.TextSecondary,
                    maxLines = 1
                )
            } else {
                Text("برای شروع، خودروی خود را اضافه کنید", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
            }
        }
        Icon(Icons.Filled.ExpandMore, contentDescription = "انتخاب خودرو", tint = NkColors.TextSecondary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleSelectorSheet(
    state: MainUiState,
    onDismiss: () -> Unit,
    onSelect: (VehicleEntity) -> Unit,
    onAddVehicle: () -> Unit,
    onManage: (VehicleEntity) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NkColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("خودروهای من", style = MaterialTheme.typography.headlineSmall, color = NkColors.TextPrimary)
            Spacer(Modifier.height(12.dp))
            state.vehicles.forEach { vehicle ->
                val isActive = vehicle.id == state.activeVehicleId
                NkCard(
                    modifier = Modifier.padding(bottom = 10.dp),
                    onClick = { onSelect(vehicle) },
                    background = if (isActive) NkColors.PrimarySoft else NkColors.Surface,
                    border = if (isActive) NkColors.Primary else NkColors.Outline,
                    contentPadding = 12
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isActive) NkColors.Primary else NkColors.SurfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.DirectionsCar,
                                    contentDescription = null,
                                    tint = if (isActive) androidx.compose.ui.graphics.Color.White else NkColors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(vehicle.nickname, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                                Text(
                                    "${vehicle.brand} ${vehicle.model} • ${PersianUtils.formatKm(vehicle.currentOdometer)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NkColors.TextSecondary
                                )
                            }
                            if (isActive) {
                                StatusChip("فعال", NkStatus.SUCCESS)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "ویرایش و مدیریت",
                                style = MaterialTheme.typography.labelMedium,
                                color = NkColors.Primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onManage(vehicle) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            if (state.vehicles.isEmpty()) {
                EmptyState(
                    title = "هنوز خودرویی ثبت نکردی",
                    message = "اولین خودرویت را اضافه کن تا پرونده نگهداری‌اش را بسازیم.",
                    icon = Icons.Filled.DirectionsCar
                )
            }
            Spacer(Modifier.height(6.dp))
            PrimaryButton(
                text = "افزودن خودرو",
                onClick = onAddVehicle
            )
        }
    }
}

@Composable
fun VehicleAvatar(vehicle: VehicleEntity, size: Int = 64, modifier: Modifier = Modifier) {
    val imageUri = vehicle.imageUri
    if (!imageUri.isNullOrBlank()) {
        coil.compose.AsyncImage(
            model = imageUri,
            contentDescription = "تصویر ${vehicle.nickname}",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier
                .size(size.dp)
                .clip(RoundedCornerShape(16.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(NkColors.PrimarySoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.DirectionsCar,
                contentDescription = "تصویر ${vehicle.nickname}",
                tint = NkColors.Primary,
                modifier = Modifier.size((size * 0.55f).dp)
            )
        }
    }
}
