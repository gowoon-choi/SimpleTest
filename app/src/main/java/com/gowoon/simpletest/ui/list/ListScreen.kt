package com.gowoon.simpletest.ui.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.gowoon.simpletest.R
import com.gowoon.simpletest.ui.components.ErrorView
import com.gowoon.simpletest.ui.components.LoadingView
import com.gowoon.simpletest.ui.components.PokemonRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    onPokemonClick: (Int) -> Unit,
    viewModel: ListViewModel = hiltViewModel(),
) {
    val pagingItems = viewModel.pagingData.collectAsLazyPagingItems()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.list_title)) }) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (pagingItems.loadState.refresh) {
                is LoadState.Loading -> LoadingView()
                is LoadState.Error -> ErrorView(
                    message = stringResource(R.string.error_list_load),
                    onRetry = { pagingItems.retry() },
                )
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(
                        count = pagingItems.itemCount,
                        key = pagingItems.itemKey { it.id },
                    ) { index ->
                        pagingItems[index]?.let { item ->
                            PokemonRow(
                                id = item.id,
                                name = item.name,
                                imageUrl = item.imageUrl,
                                isFavorite = item.id in favoriteIds,
                                onClick = { onPokemonClick(item.id) },
                                onToggleFavorite = { viewModel.toggleFavorite(item) },
                            )
                        }
                    }
                    when (pagingItems.loadState.append) {
                        is LoadState.Loading -> item {
                            Box(
                                Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
                        }
                        is LoadState.Error -> item {
                            Box(
                                Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextButton(onClick = { pagingItems.retry() }) {
                                    Text(stringResource(R.string.error_list_append))
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
