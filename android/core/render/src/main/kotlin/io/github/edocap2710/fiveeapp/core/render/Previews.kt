package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewFontScale
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

@Composable
private fun PreviewPage(content: @Composable () -> Unit) {
    FiveeTheme(dynamicColor = false) {
        Surface {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
        }
    }
}

@PreviewLightDark
@Composable
private fun FireballPreview() {
    PreviewPage {
        HeaderCard(Samples.fireballHeader, kind = Kind.Spell)
        BodyContent(Samples.fireballBody.blocks, Modifier.padding(top = 16.dp))
    }
}

@PreviewLightDark
@Composable
private fun KitchenSinkPreview() {
    PreviewPage { BodyContent(Samples.kitchenSink.blocks, Modifier.fillMaxWidth()) }
}

@PreviewLightDark
@Composable
private fun MonsterHeaderPreview() {
    PreviewPage { HeaderCard(Samples.monsterHeader, kind = Kind.Monster) }
}

@PreviewFontScale
@Composable
private fun FontScalePreview() {
    PreviewPage {
        HeaderCard(Samples.monsterHeader, kind = Kind.Monster)
        BodyContent(Samples.kitchenSink.blocks, Modifier.padding(top = 16.dp))
    }
}

@Preview(name = "Tablet", widthDp = 1100, heightDp = 800)
@Composable
private fun TabletPreview() {
    PreviewPage {
        HeaderCard(Samples.fireballHeader, kind = Kind.Spell)
        BodyContent(Samples.kitchenSink.blocks, Modifier.padding(top = 16.dp))
    }
}
