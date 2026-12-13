package com.oddlyclever.addressinput.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.oddlyclever.addressinput.AddressData
import com.oddlyclever.addressinput.AddressDataKey
import com.oddlyclever.addressinput.AddressField
import com.oddlyclever.addressinput.AddressProblemType
import com.oddlyclever.addressinput.AddressProblems
import com.oddlyclever.addressinput.ClientData
import com.oddlyclever.addressinput.FormOptions
import com.oddlyclever.addressinput.FormatInterpreter
import com.oddlyclever.addressinput.LookupKey
import com.oddlyclever.addressinput.RegionDataConstants
import com.oddlyclever.addressinput.StandardAddressVerifier
import com.oddlyclever.addressinput.SubRegion
import com.oddlyclever.addressinput.Util
import com.oddlyclever.addressinput.nameFor
import com.oddlyclever.addressinput.subRegions

/**
 * An address form for one country: a country picker, then the fields that country's addresses use, in its order and
 * with its labels, each checked by the [verifier] as it changes.
 *
 * The form holds no state of its own beyond open menus; [address] is the whole value and every edit comes back
 * through [onAddressChanged], so the caller decides what to keep and when. Choosing another country starts a new,
 * empty address in that country, because the other fields' meaning depends on it.
 *
 * Everything that is policy is a parameter: which fields show ([formOptions] hides or locks them, and drops
 * countries from the picker), what countries and fields are called ([countryName], [fieldLabel]) and what a problem
 * says ([problemMessage]), so a consumer can localise them, and which problems are worth showing at all
 * ([ignoredProblems]: a record of a park needs no postal code, a shipping form does). Colours and shapes come from
 * the caller's `MaterialTheme`.
 *
 * @param clientData Where the country's sub-regions come from. The administrative area is a menu when the country
 * has them, and a text field when it has none or they could not be loaded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressInputForm(
    address: AddressData,
    onAddressChanged: (AddressData) -> Unit,
    clientData: ClientData,
    verifier: StandardAddressVerifier,
    modifier: Modifier = Modifier,
    formOptions: FormOptions.Snapshot = FormOptions().createSnapshot(),
    countryName: (String) -> String = ::getCountryName,
    fieldLabel: (AddressField, String) -> String = ::getFieldLabel,
    problemMessage: (AddressProblemType, String) -> String = ::getProblemMessage,
    ignoredProblems: Set<AddressProblemType> = emptySet(),
) {
    val country = address.postalCountry ?: DEFAULT_REGION
    val countryCodes = remember(formOptions, countryName) {
        RegionDataConstants.getCountryFormatMap().keys
            .filter { it != DEFAULT_REGION && !formOptions.isBlacklistedRegion(it) }
            .sortedBy { countryName(it) }
    }

    var subRegions by remember(country) { mutableStateOf<List<SubRegion>>(emptyList()) }
    LaunchedEffect(country) { subRegions = clientData.subRegions(country) }

    var problems by remember { mutableStateOf<AddressProblems?>(null) }
    LaunchedEffect(address) {
        problems = AddressProblems().also { verifier.verify(address, it) }
    }

    val fields = remember(country, formOptions, address.languageCode) {
        val script = if (address.languageCode?.let { Util.isExplicitLatinScript(it) } == true) {
            LookupKey.ScriptType.LATIN
        } else {
            LookupKey.ScriptType.LOCAL // privacy-check: allow
        }
        visibleFields(FormatInterpreter(formOptions).getAddressFieldOrder(script, country), formOptions)
    }
    val required = remember(country) { FormatInterpreter.getRequiredFields(country) }
    val markRequired = AddressProblemType.MISSING_REQUIRED_FIELD !in ignoredProblems

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!formOptions.isHidden(AddressField.COUNTRY)) {
            ChoiceField(
                label = fieldLabel(AddressField.COUNTRY, country),
                shown = address.postalCountry?.let(countryName).orEmpty(),
                choices = countryCodes.map { it to countryName(it) },
                enabled = !formOptions.isReadonly(AddressField.COUNTRY),
                onChosen = { code -> onAddressChanged(AddressData.builder().setCountry(code).build()) },
            )
        }

        fields.forEach { field ->
            val verified = verifiedAs(field)
            val readOnly = isReadonly(field, formOptions)
            val label = fieldLabel(field, country).let { if (markRequired && verified in required) "$it *" else it }
            val problem = verified?.let { problems?.getProblem(it) }?.takeIf { it !in ignoredProblems }
            val supporting: (@Composable () -> Unit)? = problem?.let { { Text(problemMessage(it, fieldLabel(field, country))) } }
            val value = address.getFieldValueSafe(field).orEmpty()

            if (field == AddressField.ADMIN_AREA && subRegions.isNotEmpty()) {
                ChoiceField(
                    label = label,
                    shown = subRegions.nameFor(value).orEmpty(),
                    choices = subRegions.map { it.key to it.name },
                    enabled = !readOnly,
                    isError = problem != null,
                    supportingText = supporting,
                    onChosen = { key -> onAddressChanged(AddressData.builder(address).setField(field, key).build()) },
                )
            } else {
                OutlinedTextField(
                    value = value,
                    onValueChange = { onAddressChanged(AddressData.builder(address).setField(field, it).build()) },
                    label = { Text(label) },
                    readOnly = readOnly,
                    isError = problem != null,
                    supportingText = supporting,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = if (field == AddressField.POSTAL_CODE) KeyboardCapitalization.Characters else KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** A read-only field that opens a menu of [choices], each a value and what it shows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(
    label: String,
    shown: String,
    choices: List<Pair<String, String>>,
    enabled: Boolean,
    onChosen: (String) -> Unit,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = enabled && it }) {
        OutlinedTextField(
            value = shown,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            isError = isError,
            supportingText = supportingText,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onChosen(value)
                    },
                )
            }
        }
    }
}

/** The region whose format applies when an address has no country: libaddressinput's generic one. */
private const val DEFAULT_REGION = "ZZ"

/** The fields to show, in [order], without the country (it has its own picker) and without hidden ones. Pure. */
internal fun visibleFields(order: List<AddressField>, formOptions: FormOptions.Snapshot): List<AddressField> =
    order.filter { it != AddressField.COUNTRY && !formOptions.isHidden(it) && !(isStreetLine(it) && formOptions.isHidden(AddressField.STREET_ADDRESS)) }

/** Whether [field] is locked, by its own name or, for a line of the street, as the street. */
internal fun isReadonly(field: AddressField, formOptions: FormOptions.Snapshot): Boolean =
    formOptions.isReadonly(field) || (isStreetLine(field) && formOptions.isReadonly(AddressField.STREET_ADDRESS))

/**
 * The field that [field]'s problems are found under, or null when it has none to show. The form has the street as two
 * lines and the verifier as one field, so what is wrong with it shows on the first.
 */
@Suppress("DEPRECATION")
internal fun verifiedAs(field: AddressField): AddressField? = when (field) {
    AddressField.ADDRESS_LINE_1 -> AddressField.STREET_ADDRESS
    AddressField.ADDRESS_LINE_2 -> null
    else -> field
}

@Suppress("DEPRECATION")
private fun isStreetLine(field: AddressField): Boolean = field == AddressField.ADDRESS_LINE_1 || field == AddressField.ADDRESS_LINE_2

/** The sub-regions of [countryCode] as key and name pairs. */
internal suspend fun getSubRegions(clientData: ClientData, countryCode: String): List<Pair<String, String>> =
    clientData.subRegions(countryCode).map { it.key to it.name }

/** The name of the sub-region with [code], or [code] itself when the list does not have it. */
internal fun getSubRegionName(code: String, subRegions: List<Pair<String, String>>): String {
    if (code.isEmpty()) return ""
    return subRegions.firstOrNull { it.first == code }?.second ?: code
}

/**
 * The default, English name of [code], for the countries most often met; any other shows as its code. A consumer
 * with names of its own passes them as `countryName`.
 */
internal fun getCountryName(code: String): String = COUNTRY_NAMES[code] ?: code

/** The default, English label for [field] in [regionCode], named the way that country names it (State, Province, ZIP Code). */
@Suppress("DEPRECATION")
internal fun getFieldLabel(field: AddressField, regionCode: String): String {
    return when (field) {
        AddressField.COUNTRY -> "Country"
        AddressField.ADMIN_AREA -> {
            val type = FormatInterpreter.getJsonValue(regionCode, AddressDataKey.STATE_NAME_TYPE) ?: "province"
            when (type.lowercase()) {
                "state" -> "State"
                "province" -> "Province"
                "prefecture" -> "Prefecture"
                "parish" -> "Parish"
                "emirate" -> "Emirate"
                "oblast" -> "Oblast"
                "department" -> "Department"
                "county" -> "County"
                "island" -> "Island"
                "do_si" -> "Do/Si"
                "area" -> "Area"
                else -> type.replaceFirstChar { it.uppercase() }
            }
        }
        AddressField.LOCALITY -> {
            val type = FormatInterpreter.getJsonValue(regionCode, AddressDataKey.LOCALITY_NAME_TYPE) ?: "city"
            when (type.lowercase()) {
                "city" -> "City"
                "district" -> "District"
                "suburb" -> "Suburb"
                else -> type.replaceFirstChar { it.uppercase() }
            }
        }
        AddressField.DEPENDENT_LOCALITY -> {
            val type = FormatInterpreter.getJsonValue(regionCode, AddressDataKey.SUBLOCALITY_NAME_TYPE) ?: "suburb"
            when (type.lowercase()) {
                "suburb" -> "Suburb"
                "neighborhood" -> "Neighborhood"
                "district" -> "District"
                "townland" -> "Townland"
                "village_township" -> "Village/Township"
                else -> type.replaceFirstChar { it.uppercase() }
            }
        }
        AddressField.POSTAL_CODE -> {
            val type = FormatInterpreter.getJsonValue(regionCode, AddressDataKey.ZIP_NAME_TYPE) ?: "postal"
            when (type.lowercase()) {
                "zip" -> "ZIP Code"
                "postal" -> "Postal Code"
                "pin" -> "PIN Code"
                "eircode" -> "Eircode"
                else -> "Postal Code"
            }
        }
        AddressField.SORTING_CODE -> "Sorting Code"
        AddressField.STREET_ADDRESS -> "Address"
        AddressField.ORGANIZATION -> "Company / Organization"
        AddressField.RECIPIENT -> "Full Name"
        AddressField.LANDMARK_ADDRESS_DESCRIPTOR -> "Landmark Descriptor"
        AddressField.LANDMARK_AFFIX -> "Landmark Affix"
        AddressField.LANDMARK_NAME -> "Landmark Name"
        AddressField.ADDRESS_LINE_1 -> "Address Line 1"
        AddressField.ADDRESS_LINE_2 -> "Address Line 2"
    }
}

/** The default, English message for [problem] on the field labelled [label]. */
internal fun getProblemMessage(problem: AddressProblemType, label: String): String {
    return when (problem) {
        AddressProblemType.MISSING_REQUIRED_FIELD -> "$label is required"
        AddressProblemType.UNEXPECTED_FIELD -> "$label is not supported in this region"
        AddressProblemType.UNKNOWN_VALUE -> "Unknown value for $label"
        AddressProblemType.INVALID_FORMAT -> "Invalid format for $label"
        AddressProblemType.MISMATCHING_VALUE -> "Value does not match regional options"
    }
}

private val COUNTRY_NAMES = mapOf(
    "US" to "United States",
    "CA" to "Canada",
    "GB" to "United Kingdom",
    "DE" to "Germany",
    "FR" to "France",
    "JP" to "Japan",
    "CN" to "China",
    "IN" to "India",
    "BR" to "Brazil",
    "MX" to "Mexico",
    "IT" to "Italy",
    "ES" to "Spain",
    "AU" to "Australia",
    "NZ" to "New Zealand",
    "NL" to "Netherlands",
    "CH" to "Switzerland",
    "SE" to "Sweden",
    "NO" to "Norway",
    "DK" to "Denmark",
    "FI" to "Finland",
    "IE" to "Ireland",
    "ZA" to "South Africa",
    "SG" to "Singapore",
    "KR" to "South Korea",
    "RU" to "Russia",
    "HK" to "Hong Kong",
    "TW" to "Taiwan",
    "TH" to "Thailand",
    "MY" to "Malaysia",
    "AR" to "Argentina",
    "CO" to "Colombia",
    "CL" to "Chile",
)
