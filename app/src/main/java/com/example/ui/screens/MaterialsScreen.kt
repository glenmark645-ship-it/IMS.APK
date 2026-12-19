package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.AccountEntity
import com.example.data.MaterialEntity
import com.example.ui.components.MaterialThumbnail
import com.example.ui.components.PhotoPreviewBox
import com.example.ui.components.SectionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StockBadge
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalStockColors
import com.example.ui.theme.MetricNumberStyle
import com.example.util.ImageHelper
import com.example.util.QrHelper
import kotlinx.coroutines.launch

@Composable
fun MaterialsScreen(
    currentUser: AccountEntity,
    materials: List<MaterialEntity>,
    onAddMaterial: (code: String, name: String, unit: String, stock: String, photoBase64: String, onDone: () -> Unit) -> Unit,
    onUpdateMaterial: (id: String, code: String, name: String, unit: String, stock: String, photoBase64: String, onDone: () -> Unit) -> Unit,
    onDeleteMaterial: (id: String, onDone: () -> Unit) -> Unit,
    onExportPdf: () -> Unit,
    onSaveQrPng: (code: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stockColors = LocalStockColors.current

    var searchQuery by remember { mutableStateOf("") }
    var addExpanded by remember { mutableStateOf(true) }
    var newCode by remember { mutableStateOf("") }
    var newUnit by remember { mutableStateOf("pcs") }
    var newName by remember { mutableStateOf("") }
    var newStock by remember { mutableStateOf("0") }
    var newPhotoBase64 by remember { mutableStateOf("") }

    var qrModalMaterial by remember { mutableStateOf<MaterialEntity?>(null) }
    var editModalMaterial by remember { mutableStateOf<MaterialEntity?>(null) }

    val newPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageHelper.compressUriToBase64(context, uri, maxDimension = 260, quality = 72)
                if (encoded.isNotBlank()) newPhotoBase64 = encoded
            }
        }
    }

    val filteredMaterials = remember(materials, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) materials
        else materials.filter { it.code.lowercase().contains(q) || it.name.lowercase().contains(q) }
    }

    val totalStock = remember(materials) { materials.sumOf { it.stock } }
    val lowStockCount = remember(materials) { materials.count { it.isLowStock } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // KPI Summary Row
        item(key = "kpi_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KpiMiniCard(
                    label = "Items",
                    value = materials.size.toString(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                KpiMiniCard(
                    label = "Total Stock",
                    value = totalStock.toString(),
                    accent = stockColors.stockIn,
                    modifier = Modifier.weight(1f),
                )
                KpiMiniCard(
                    label = "Low (≤5)",
                    value = lowStockCount.toString(),
                    accent = if (lowStockCount > 0) stockColors.stockOut else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Admin-only Add Material Form
        if (currentUser.isAdmin) {
            item(key = "admin_add_card") {
                SectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { addExpanded = !addExpanded }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeader(
                            title = stringResource(R.string.materials_add_title),
                            icon = Icons.Rounded.AddCircle,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { addExpanded = !addExpanded }) {
                            Icon(
                                imageVector = if (addExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (addExpanded) "Itago ang form" else "Buksan ang form",
                            )
                        }
                    }

                    AnimatedVisibility(visible = addExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = newCode,
                                    onValueChange = { newCode = it },
                                    label = { Text("Material Code") },
                                    placeholder = { Text("Hal. MAT-003") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_mat_code_input"),
                                )
                                OutlinedTextField(
                                    value = newUnit,
                                    onValueChange = { newUnit = it },
                                    label = { Text("Unit") },
                                    placeholder = { Text("pcs, box") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .testTag("new_mat_unit_input"),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = newName,
                                    onValueChange = { newName = it },
                                    label = { Text("Pangalan ng Material") },
                                    placeholder = { Text("Hal. Cement 40kg") },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_mat_name_input"),
                                )
                                OutlinedTextField(
                                    value = newStock,
                                    onValueChange = { newStock = it.filter(Char::isDigit).take(7) },
                                    label = { Text("Stock") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(0.6f)
                                        .testTag("new_mat_stock_input"),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        newPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("new_mat_photo_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (newPhotoBase64.isBlank()) "Photo (Opsyonal)" else "Palitan Photo")
                                }
                                if (newPhotoBase64.isNotBlank()) {
                                    PhotoPreviewBox(base64 = newPhotoBase64, size = 48.dp)
                                }
                            }

                            Button(
                                onClick = {
                                    onAddMaterial(newCode, newName, newUnit, newStock, newPhotoBase64) {
                                        newCode = ""
                                        newName = ""
                                        newStock = "0"
                                        newPhotoBase64 = ""
                                    }
                                },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_material_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Idagdag sa Listahan")
                            }
                        }
                    }
                }
            }
        }

        // Materials List Header + Search
        item(key = "list_header") {
            SectionCard {
                SectionHeader(
                    title = stringResource(R.string.materials_list_title),
                    icon = Icons.Rounded.Inventory2,
                    trailing = {
                        Button(
                            onClick = onExportPdf,
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("save_materials_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.action_save_pdf),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.materials_search_hint)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_material_input"),
                )
            }
        }

        if (filteredMaterials.isEmpty()) {
            item(key = "empty_materials") {
                SectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "Walang nahanap na material.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(filteredMaterials, key = { it.id }) { mat ->
                MaterialListRow(
                    material = mat,
                    isAdmin = currentUser.isAdmin,
                    onQrClick = { qrModalMaterial = mat },
                    onEditClick = { editModalMaterial = mat },
                )
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(12.dp)) }
    }

    qrModalMaterial?.let { mat ->
        QrCodeDialog(
            material = mat,
            onSavePng = { onSaveQrPng(mat.code) },
            onDismiss = { qrModalMaterial = null },
        )
    }

    editModalMaterial?.let { mat ->
        EditMaterialDialog(
            material = mat,
            onSave = { code, name, unit, stock, photoBase64 ->
                onUpdateMaterial(mat.id, code, name, unit, stock, photoBase64) {
                    editModalMaterial = null
                }
            },
            onDelete = {
                onDeleteMaterial(mat.id) { editModalMaterial = null }
            },
            onDismiss = { editModalMaterial = null },
        )
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MetricNumberStyle,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MaterialListRow(
    material: MaterialEntity,
    isAdmin: Boolean,
    onQrClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    SectionCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MaterialThumbnail(material = material, size = 54.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = material.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Code: ${material.code}",
                    style = CodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StockBadge(stock = material.stock, unit = material.unit)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onQrClick,
                    modifier = Modifier.testTag("qr_button_${material.code}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "Ipakita ang QR ng ${material.name}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("edit_button_${material.code}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "I-edit ang ${material.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrCodeDialog(
    material: MaterialEntity,
    onSavePng: () -> Unit,
    onDismiss: () -> Unit,
) {
    val qrBitmap = remember(material.code) {
        QrHelper.generateQrBitmap(material.code, sizePx = 560)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Item QR Code",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "${material.code} — ${material.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR code para sa ${material.code}",
                            modifier = Modifier
                                .padding(14.dp)
                                .size(210.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(14.dp)
                                .size(210.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Hindi magawa ang QR")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onSavePng,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_qr_png_button"),
                    ) {
                        Text(stringResource(R.string.action_save_qr))
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun EditMaterialDialog(
    material: MaterialEntity,
    onSave: (code: String, name: String, unit: String, stock: String, photoBase64: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stockColors = LocalStockColors.current

    var code by remember(material.id) { mutableStateOf(material.code) }
    var unit by remember(material.id) { mutableStateOf(material.unit) }
    var name by remember(material.id) { mutableStateOf(material.name) }
    var stock by remember(material.id) { mutableStateOf(material.stock.toString()) }
    var photoBase64 by remember(material.id) { mutableStateOf(material.photoBase64) }
    var confirmDelete by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = ImageHelper.compressUriToBase64(context, uri, maxDimension = 260, quality = 72)
                if (encoded.isNotBlank()) photoBase64 = encoded
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Edit Material (Admin)",
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Material Code") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(0.75f),
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Pangalan ng Material") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = stock,
                    onValueChange = { stock = it.filter(Char::isDigit).take(7) },
                    label = { Text("Stock Quantity") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Palitan Photo")
                    }
                    if (photoBase64.isNotBlank()) {
                        PhotoPreviewBox(base64 = photoBase64, size = 48.dp)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onSave(code, name, unit, stock, photoBase64) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
                Button(
                    onClick = { confirmDelete = true },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = stockColors.stockOut,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_delete))
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Burahin ang Material?") },
            text = { Text("Sigurado ka bang buburahin ang ${material.code} — ${material.name}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("Burahin", color = stockColors.stockOut, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
