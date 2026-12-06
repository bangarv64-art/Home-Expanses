package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PaymentMode
import com.example.data.RentPaymentEntity
import com.example.ui.HisobUiState
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPillBadge
import com.example.ui.theme.WhatsAppGreen
import com.example.util.FormatUtils
import com.example.util.LocalStrings
import com.example.util.ReceiptImageManager
import kotlin.math.max

@Composable
fun RentMeterScreen(
    uiState: HisobUiState,
    onNavigateBackHome: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectMonth: (String) -> Unit,
    onSaveFixedRates: (baseRent: Double, ratePerUnit: Double, landlordName: String) -> Unit,
    onSaveMeter: (
        prevReading: Double,
        currReading: Double?,
        prevPending: Double,
        baseRentSnapshot: Double,
        ratePerUnitSnapshot: Double
    ) -> Unit,
    onOpenAddPayment: () -> Unit,
    onDeletePayment: (RentPaymentEntity) -> Unit,
    onViewReceipt: (RentPaymentEntity) -> Unit,
    onShareWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBackHome)
    val s = LocalStrings.current

    var settingsExpanded by remember { mutableStateOf(uiState.settings.baseMonthlyRent <= 0.0) }
    var rentInput by remember(uiState.settings) {
        mutableStateOf(
            if (uiState.settings.baseMonthlyRent > 0.0) FormatUtils.formatCleanNumber(uiState.settings.baseMonthlyRent) else ""
        )
    }
    var rateInput by remember(uiState.settings) {
        mutableStateOf(FormatUtils.formatCleanNumber(uiState.settings.electricityRatePerUnit))
    }
    var landlordInput by remember(uiState.settings) {
        mutableStateOf(uiState.settings.landlordName)
    }

    var prevReadInput by remember { mutableStateOf("") }
    var currReadInput by remember { mutableStateOf("") }
    var prevPendingInput by remember { mutableStateOf("") }

    LaunchedEffect(uiState.selectedMonthKey, uiState.currentMeter, uiState.autoPreviousReading) {
        val m = uiState.currentMeter
        prevReadInput = if (m != null) {
            FormatUtils.formatCleanNumber(m.previousReading)
        } else if (uiState.autoPreviousReading > 0.0) {
            FormatUtils.formatCleanNumber(uiState.autoPreviousReading)
        } else {
            ""
        }
        currReadInput = m?.currentReading?.let { FormatUtils.formatCleanNumber(it) } ?: ""
        prevPendingInput = if (m != null && m.previousPendingBalance > 0.0) {
            FormatUtils.formatCleanNumber(m.previousPendingBalance)
        } else {
            ""
        }
    }

    val effectiveBaseRent = uiState.currentMeter?.baseRentOverride ?: uiState.settings.baseMonthlyRent
    val effectiveRate = uiState.currentMeter?.ratePerUnitOverride ?: uiState.settings.electricityRatePerUnit

    val prevVal = prevReadInput.toDoubleOrNull() ?: 0.0
    val currVal = currReadInput.toDoubleOrNull()
    val prevPendingVal = prevPendingInput.toDoubleOrNull() ?: 0.0
    val liveUnits = if (currVal != null && currVal >= prevVal) currVal - prevVal else 0.0
    val liveLightBill = liveUnits * effectiveRate
    val liveGrandTotal = effectiveBaseRent + liveLightBill + prevPendingVal
    val livePaid = uiState.monthPayments.sumOf { it.amountPaid }
    val liveRemaining = max(0.0, liveGrandTotal - livePaid)
    val readingError = currVal != null && currVal < prevVal

    var paymentToDelete by remember { mutableStateOf<RentPaymentEntity?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("rent_meter_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = s.rentScreenTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = s.rentScreenSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Fixed Rates Collapsible Card
        item {
            CleanCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = if (settingsExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.outlineVariant
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { settingsExpanded = !settingsExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("fixed_rates_header"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = s.fixedRatesTitle,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${s.rentShort} ${FormatUtils.formatRupee(uiState.settings.baseMonthlyRent)} • ${FormatUtils.formatRupee(uiState.settings.electricityRatePerUnit)}${s.perUnitSuffix}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Icon(
                            imageVector = if (settingsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle settings"
                        )
                    }

                    AnimatedVisibility(visible = settingsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            OutlinedTextField(
                                value = rentInput,
                                onValueChange = { rentInput = FormatUtils.sanitizeDecimalInput(it) },
                                label = { Text(s.baseRentLabel) },
                                prefix = { Text("₹ ") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("base_rent_input")
                            )
                            OutlinedTextField(
                                value = rateInput,
                                onValueChange = { rateInput = FormatUtils.sanitizeDecimalInput(it) },
                                label = { Text(s.unitRateLabel) },
                                prefix = { Text("₹ ") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("unit_rate_input")
                            )
                            OutlinedTextField(
                                value = landlordInput,
                                onValueChange = { landlordInput = it },
                                label = { Text(s.landlordNameLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSaveFixedRates(
                                        rentInput.toDoubleOrNull() ?: 0.0,
                                        rateInput.toDoubleOrNull() ?: 0.0,
                                        landlordInput
                                    )
                                    settingsExpanded = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_rates_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.saveFixedRates)
                            }
                        }
                    }
                }
            }
        }

        item {
            MonthYearSelectorBar(
                monthKey = uiState.selectedMonthKey,
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                onSelectMonth = onSelectMonth
            )
        }

        item {
            SectionHeader(
                title = s.meterCalcTitle,
                icon = Icons.Rounded.Bolt
            )
        }

        item {
            CleanCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = prevReadInput,
                            onValueChange = { prevReadInput = FormatUtils.sanitizeDecimalInput(it) },
                            label = { Text(s.previousReadingLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("prev_reading_input")
                        )
                        OutlinedTextField(
                            value = currReadInput,
                            onValueChange = { currReadInput = FormatUtils.sanitizeDecimalInput(it) },
                            label = { Text(s.currentReadingLabel) },
                            isError = readingError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("curr_reading_input")
                        )
                    }

                    if (uiState.currentMeter == null && uiState.autoPreviousReading > 0.0) {
                        Text(
                            text = s.autoFilledPrevHint(FormatUtils.formatCleanNumber(uiState.autoPreviousReading)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (readingError) {
                        Text(
                            text = s.readingErrorText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = prevPendingInput,
                        onValueChange = { prevPendingInput = FormatUtils.sanitizeDecimalInput(it) },
                        label = { Text(s.prevPendingLabel) },
                        prefix = { Text("₹ ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prev_pending_input")
                    )

                    if (uiState.prevMonthRemainingBalance > 0.01 &&
                        (prevPendingInput.toDoubleOrNull() ?: 0.0) <= 0.01
                    ) {
                        AssistChip(
                            onClick = {
                                prevPendingInput = FormatUtils.formatCleanNumber(uiState.prevMonthRemainingBalance)
                            },
                            label = {
                                Text(
                                    s.fillLastMonthDue(FormatUtils.formatRupee(uiState.prevMonthRemainingBalance)),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CalcLine(
                                label = s.totalUnitsLabel,
                                value = "${FormatUtils.formatCleanNumber(liveUnits)} ${s.unitsWord}"
                            )
                            CalcLine(
                                label = "${s.lightBillLabel} (${FormatUtils.formatCleanNumber(liveUnits)} × ${FormatUtils.formatRupee(effectiveRate)})",
                                value = FormatUtils.formatRupee(liveLightBill)
                            )
                            CalcLine(
                                label = s.baseRoomRentCalcLabel,
                                value = FormatUtils.formatRupee(effectiveBaseRent)
                            )
                            if (prevPendingVal > 0.01) {
                                CalcLine(
                                    label = s.prevPendingCalcLabel,
                                    value = FormatUtils.formatRupee(prevPendingVal)
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.grandTotalPayableLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = FormatUtils.formatRupee(liveGrandTotal),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveMeter(
                                    prevVal,
                                    currVal,
                                    prevPendingVal,
                                    uiState.settings.baseMonthlyRent,
                                    uiState.settings.electricityRatePerUnit
                                )
                            },
                            enabled = !readingError,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(50.dp)
                                .testTag("save_meter_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.saveBill, maxLines = 1)
                        }

                        Button(
                            onClick = onShareWhatsApp,
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("share_whatsapp_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.cd_share_whatsapp),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(s.whatsappLabel, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Remaining Balance Banner
        item {
            val hasDue = liveRemaining > 0.01
            val isPaid = liveGrandTotal > 0.01 && !hasDue
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = when {
                    hasDue -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    isPaid -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        hasDue -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        isPaid -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.remainingBalanceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = s.paidOfFormat(
                                FormatUtils.formatRupee(livePaid),
                                FormatUtils.formatRupee(liveGrandTotal)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (isPaid) "₹0 • ${s.paidWord}" else FormatUtils.formatRupee(liveRemaining),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (hasDue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Landlord Payment Log Header
        item {
            SectionHeader(
                title = s.paymentLogTitle,
                icon = Icons.Rounded.Payments,
                trailing = {
                    Button(
                        onClick = onOpenAddPayment,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("add_payment_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.add, style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
        }

        if (uiState.monthPayments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = s.noPaymentsTitle,
                    subtitle = s.noPaymentsSub
                )
            }
        } else {
            items(uiState.monthPayments, key = { it.id }) { payment ->
                PaymentLogItemCard(
                    payment = payment,
                    onViewReceipt = { onViewReceipt(payment) },
                    onDelete = { paymentToDelete = payment }
                )
            }
        }
    }

    if (paymentToDelete != null) {
        val target = paymentToDelete!!
        AlertDialog(
            onDismissRequest = { paymentToDelete = null },
            title = { Text(s.deletePaymentTitle) },
            text = {
                Text(
                    s.deletePaymentBody(
                        FormatUtils.formatRupee(target.amountPaid),
                        FormatUtils.formatDate(target.dateMillis)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePayment(target)
                        paymentToDelete = null
                    }
                ) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentToDelete = null }) {
                    Text(s.cancel)
                }
            }
        )
    }
}

@Composable
private fun CalcLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PaymentLogItemCard(
    payment: RentPaymentEntity,
    onViewReceipt: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val mode = PaymentMode.fromKey(payment.paymentMode)
    val receiptFile = remember(payment.receiptFileName) {
        ReceiptImageManager.getReceiptFile(context, payment.receiptFileName)
    }

    CleanCard(modifier = Modifier.testTag("payment_card_${payment.id}")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = FormatUtils.formatRupee(payment.amountPaid),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusPillBadge(
                            text = s.paymentModeShort(mode),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = FormatUtils.formatDate(payment.dateMillis) +
                            if (payment.note.isNotBlank()) " • ${payment.note}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (receiptFile != null) {
                Surface(
                    onClick = onViewReceipt,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("view_receipt_button_${payment.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = receiptFile,
                            contentDescription = stringResource(R.string.cd_receipt_thumbnail),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.viewReceipt,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = s.viewReceiptSub(
                                    ReceiptImageManager.formatFileSizeKb(context, payment.receiptFileName)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }
    }
}
