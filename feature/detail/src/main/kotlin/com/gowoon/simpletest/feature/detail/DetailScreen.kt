package com.gowoon.simpletest.feature.detail

import android.view.LayoutInflater
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.load
import com.gowoon.simpletest.core.designsystem.R as DesignSystemR
import com.gowoon.simpletest.core.ui.R as UiR
import com.gowoon.simpletest.feature.detail.databinding.DetailContentBinding
import com.gowoon.simpletest.feature.detail.databinding.ItemStatBinding
import com.gowoon.simpletest.feature.detail.databinding.ItemTypeChipBinding
import com.gowoon.simpletest.core.ui.ErrorView
import com.gowoon.simpletest.core.ui.LoadingView
import androidx.compose.ui.viewinterop.AndroidViewBinding
import com.gowoon.simpletest.core.model.PokemonDetail
import com.gowoon.simpletest.feature.detail.util.DetailUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val success = state as? DetailUiState.Success

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(success?.detail?.name ?: "")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(DesignSystemR.drawable.ic_arrow_back),
                            contentDescription = stringResource(UiR.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (success != null) {
                        IconButton(onClick = viewModel::toggleFavorite) {
                            Icon(
                                painter = painterResource(
                                    if (success.isFavorite) DesignSystemR.drawable.ic_favorite_filled
                                    else DesignSystemR.drawable.ic_favorite_border,
                                ),
                                contentDescription = stringResource(
                                    if (success.isFavorite) UiR.string.cd_unfavorite else UiR.string.cd_favorite,
                                ),
                                tint = if (success.isFavorite) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val state = state) {
                is DetailUiState.Loading -> LoadingView()
                is DetailUiState.Error -> ErrorView(
                    message = stringResource(R.string.error_detail_load),
                    onRetry = viewModel::retry,
                )
                is DetailUiState.Success -> DetailContent(state.detail)
            }
        }
    }
}

// Loading, Error View는 재사용하고 싶어서 content만 xml로 넣었습니다.
@Composable
private fun DetailContent(detail: PokemonDetail) {
    AndroidViewBinding(
        factory = DetailContentBinding::inflate,
        modifier = Modifier.fillMaxSize(),
    ) {
        this.detail = detail
        executePendingBindings()

        val context = root.context

        // coil 사용, xml에서 로드하려면 바인딩 어댑터 필요, 그럼 kapt도 필요. kapt까지 넣고 싶지 않아서 코드로 로딩
        imageView.load(detail.imageUrl)

        // recyclerview까지는 불필요해 보여서 동적 생성.
        typeContainer.removeAllViews()
        detail.types.forEach { type ->
            val chip = ItemTypeChipBinding.inflate(LayoutInflater.from(context), typeContainer, false)
            chip.type = type
            typeContainer.addView(chip.root)
        }

        // 동적 생성.
        statsContainer.removeAllViews()
        detail.stats.forEach { stat ->
            val row = ItemStatBinding.inflate(LayoutInflater.from(context), statsContainer, false)
            row.stat = stat
            statsContainer.addView(row.root)
        }
    }
}
