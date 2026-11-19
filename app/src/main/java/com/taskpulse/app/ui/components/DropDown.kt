package com.taskpulse.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem

@Composable
fun <T> GenericDropdown(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    itemLabel: (T) -> String,
    label: String,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier) {

         OutlinedTextField(
             value = itemLabel(selectedItem),
             onValueChange = {},
             readOnly = true,
             label = { Text(label) },
             trailingIcon = {
                 IconButton(onClick = { expanded = !expanded }) {
                     Icon(
                         imageVector = Icons.Default.ArrowDropDown,
                         contentDescription = "Show options",
                         // ArrowDropUp is only in material-icons-extended, so flip the down arrow instead.
                         modifier = Modifier.rotate(if (expanded) 180f else 0f)
                     )
                 }
             },
             modifier = Modifier.fillMaxWidth()
         )

         DropdownMenu(
             expanded = expanded,
             onDismissRequest = { expanded = false }
         ) {
             items.forEach { item ->
                 DropdownMenuItem(
                     text = { Text(itemLabel(item)) },
                     onClick = {
                         onItemSelected(item)
                         expanded = false
                     }
                 )
             }
         }
     }
}
