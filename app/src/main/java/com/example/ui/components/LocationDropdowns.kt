package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.IndiaLocationCatalog
import com.example.data.IndianCity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateCityDropdownSection(
    selectedState: String,
    selectedCity: String,
    onStateSelected: (state: String, defaultCity: IndianCity?) -> Unit,
    onCitySelected: (IndianCity) -> Unit,
    modifier: Modifier = Modifier,
    sectionTitle: String = "State & City",
    stateLabel: String = "State / Union Territory",
    cityLabel: String = "City",
    allowAllIndia: Boolean = false,
    onAllIndiaSelected: () -> Unit = {},
    onAllCitiesInStateSelected: (String) -> Unit = {},
    onDetectGpsClick: (() -> Unit)? = null,
    isDetectingGps: Boolean = false,
    gpsButtonLabel: String = "Update Current Location",
    gpsStatusNote: String? = null,
    testTagPrefix: String = "location"
) {
    var stateExpanded by remember { mutableStateOf(false) }
    var cityExpanded by remember { mutableStateOf(false) }

    val normalizedState = remember(selectedState, allowAllIndia) {
        if (allowAllIndia && selectedState.isBlank()) "" else IndiaLocationCatalog.normalizeStateName(selectedState)
    }
    val citiesForSelectedState = remember(normalizedState) {
        if (normalizedState.isBlank()) emptyList() else IndiaLocationCatalog.citiesForState(normalizedState)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = sectionTitle, style = MaterialTheme.typography.titleMedium)
            if (onDetectGpsClick != null) {
                OutlinedButton(
                    onClick = onDetectGpsClick,
                    enabled = !isDetectingGps,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("${testTagPrefix}_detect_gps_button")
                ) {
                    if (isDetectingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("Detecting...")
                    } else {
                        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(gpsButtonLabel)
                    }
                }
            }
        }

        if (!gpsStatusNote.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = gpsStatusNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(10.dp))

        // State Dropdown
        ExposedDropdownMenuBox(
            expanded = stateExpanded,
            onExpandedChange = { stateExpanded = !stateExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = if (allowAllIndia && normalizedState.isBlank()) "All India (All States)" else normalizedState,
                onValueChange = {},
                readOnly = true,
                label = { Text(stateLabel) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_state_dropdown")
            )
            ExposedDropdownMenu(
                expanded = stateExpanded,
                onDismissRequest = { stateExpanded = false },
                modifier = Modifier.heightIn(max = 300.dp)
            ) {
                if (allowAllIndia) {
                    DropdownMenuItem(
                        text = { Text("All India (All States)") },
                        onClick = {
                            stateExpanded = false
                            onAllIndiaSelected()
                        }
                    )
                }
                IndiaLocationCatalog.states.forEach { stateName ->
                    DropdownMenuItem(
                        text = { Text(stateName) },
                        onClick = {
                            stateExpanded = false
                            val defaultCity = IndiaLocationCatalog.citiesForState(stateName).firstOrNull()
                            onStateSelected(stateName, defaultCity)
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // City Dropdown
        val cityDisplay = when {
            allowAllIndia && normalizedState.isBlank() -> "All Cities across India"
            allowAllIndia && selectedCity.isBlank() -> "All Cities in $normalizedState"
            selectedCity.isNotBlank() -> selectedCity
            else -> citiesForSelectedState.firstOrNull()?.name ?: "Select City"
        }

        ExposedDropdownMenuBox(
            expanded = cityExpanded,
            onExpandedChange = {
                if (!allowAllIndia || normalizedState.isNotBlank()) {
                    cityExpanded = !cityExpanded
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = cityDisplay,
                onValueChange = {},
                readOnly = true,
                enabled = !allowAllIndia || normalizedState.isNotBlank(),
                label = { Text(cityLabel) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityExpanded) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_city_dropdown")
            )
            ExposedDropdownMenu(
                expanded = cityExpanded,
                onDismissRequest = { cityExpanded = false },
                modifier = Modifier.heightIn(max = 300.dp)
            ) {
                if (allowAllIndia && normalizedState.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("All Cities in $normalizedState") },
                        onClick = {
                            cityExpanded = false
                            onAllCitiesInStateSelected(normalizedState)
                        }
                    )
                }
                citiesForSelectedState.forEach { cityObj ->
                    DropdownMenuItem(
                        text = { Text(cityObj.name) },
                        onClick = {
                            cityExpanded = false
                            onCitySelected(cityObj)
                        }
                    )
                }
            }
        }
    }
}
