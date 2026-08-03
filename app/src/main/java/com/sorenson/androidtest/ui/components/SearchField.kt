package com.sorenson.androidtest.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import com.sorenson.androidtest.R
import com.sorenson.androidtest.ui.theme.SorensonTheme

/**
 * Catalog search input.
 *
 * The field is stateless: it renders [query] and reports every keystroke. Debouncing belongs to the
 * ViewModel, not here, so it is covered by a plain JVM test rather than a UI one.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.catalog_search_label)) },
        placeholder = { Text(stringResource(R.string.catalog_search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = stringResource(R.string.catalog_search_clear),
                    )
                }
            }
        },
        keyboardOptions =
            androidx.compose.foundation.text
                .KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Preview(name = "Search field — empty", showBackground = true)
@Composable
private fun PreviewSearchFieldEmpty() {
    SorensonTheme { SearchField(query = "", onQueryChange = {}) }
}

@Preview(name = "Search field — with query", showBackground = true)
@Composable
private fun PreviewSearchFieldWithQuery() {
    SorensonTheme { SearchField(query = "nature", onQueryChange = {}) }
}
