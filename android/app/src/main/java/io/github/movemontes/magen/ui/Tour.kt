package io.github.movemontes.magen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.movemontes.magen.Magen
import io.github.movemontes.magen.tr
import kotlinx.coroutines.delay

const val TOUR_VERSION = 2 // aumente quando o guia mudar: ele aparece de novo uma vez

class TourStep(val tab: String, val target: String?, val title: String, val text: String)

/**
 * O guia da primeira vez. Não dá para pular: não tem botão "Pular" e o "voltar" não fecha.
 * Mostra cada parte do app com um texto curto.
 */
val TOUR = listOf(
    TourStep("inicio", null, "Bem-vindo ao Magen",
        "O Magen bloqueia sites adultos neste aparelho. Veja em 1 minuto como ele funciona."),
    TourStep("inicio", "hero", "Está protegendo?",
        "Preto: protegendo. Vermelho: desligado."),
    TourStep("inicio", "stats", "Os números",
        "Bloqueios de hoje e do total, e quando as listas foram atualizadas. O nome dos sites nunca é guardado."),
    TourStep("inicio", "bar", "Os botões de baixo",
        "“Ligar a proteção” liga o Magen. Ligado, ele vira “Ver versículo”. “Atualizar listas” baixa as listas na hora, mas elas já se atualizam sozinhas todo dia."),
    TourStep("inicio", "rail", "As seções",
        "Toque aqui para trocar de seção: Início, Sites, Versículos, Proteção e Sobre."),
    TourStep("sites", "sitebox", "Sites",
        "Testar: diz se um site está bloqueado. Bloquear: vale na hora. Liberar: só para site que não é adulto. Pede uma frase e só vale 1 hora depois."),
    TourStep("versiculos", "panel", "Versículos",
        "Quando um site adulto é bloqueado, a tela fica vermelha com um versículo. Aqui você escolhe quanto tempo ela fica."),
    TourStep("protecao", "opcoes", "Proteção",
        "Deixe as duas ligadas. A primeira impede que o navegador fuja do Magen. A segunda dificulta desinstalar."),
    TourStep("protecao", "sempre", "VPN sempre ativa",
        "Ligue nas configurações de VPN: assim o Android liga o Magen sozinho, até depois de reiniciar. Não ligue “Bloquear conexões sem VPN”."),
    TourStep("sobre", "sobre", "Sobre",
        "Atualizações, idioma, doação e este guia de novo."),
    TourStep("inicio", "bar", "Agora é com você",
        "Toque em “Ligar a proteção” e aceite o pedido de VPN. Fechar o app não desliga o Magen."),
)

const val TOUR_DONE_ON = "O Magen já está ligado. Fechar o app não desliga ele: a chave da VPN, lá em cima, mostra que está protegendo."

fun tourPending(): Boolean = Magen.prefs.int("tourVisto", 0) < TOUR_VERSION

/** Onde fica cada pedaço que o tour mostra (em coordenadas da tela do app). */
class SpotMap {
    val rects = mutableStateMapOf<String, Rect>()
}

fun Modifier.spot(map: SpotMap, name: String): Modifier = onGloballyPositioned { map.rects[name] = it.boundsInRoot() }

/** Escurece o app, deixa aceso só o pedaço do passo (com borda vermelha) e mostra o balão. Toques fora do balão não fazem nada. */
@Composable
fun TourLayer(a: MainActivity) {
    val step = a.tourStep ?: return
    val s = TOUR[step]
    val density = LocalDensity.current
    val m = with(density) { 6.dp.toPx() }
    val target = s.target?.let { a.spots.rects[it] }?.let { Rect(it.left - m, it.top - m, it.right + m, it.bottom + m) }
    // Se o pedaço está mais abaixo na página, rola até ele aparecer inteiro.
    LaunchedEffect(step) {
        a.scroll.scrollTo(0)
        delay(120)
        val r = s.target?.let { a.spots.rects[it] } ?: return@LaunchedEffect
        val v = a.spots.rects["page"] ?: return@LaunchedEffect
        if (r.top < v.top || r.bottom > v.bottom) {
            val pad = with(density) { 24.dp.toPx() }
            val by = if (r.height + 2 * pad > v.height) r.top - v.top - pad else r.bottom - v.bottom + pad
            if (by > 0) a.scroll.animateScrollBy(by)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        // O escuro: toque nele não faz nada (o balão fica sempre na frente).
        Canvas(Modifier.fillMaxSize()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .clickable(remember { MutableInteractionSource() }, null) {}) {
            drawRect(Color(0x8C000000))
            if (target != null) {
                drawRect(Color.Black, topLeft = target.topLeft, size = target.size, blendMode = BlendMode.Clear)
                drawRect(T.RED, topLeft = target.topLeft - Offset(1f, 1f), size = Size(target.width + 2, target.height + 2),
                         style = Stroke(3.dp.toPx()))
            }
        }
        var bsize by remember { mutableStateOf(IntSize.Zero) }
        val gap = with(density) { 14.dp.toPx() }
        val bw = bsize.width.toFloat(); val bh = bsize.height.toFloat()
        var x: Float; var y: Float
        if (target == null) {
            x = (w - bw) / 2; y = (h - bh) / 2
        } else if (h - target.bottom >= bh + gap) { // cabe embaixo
            x = target.left; y = target.bottom + gap
        } else if (target.top >= bh + gap) { // cabe em cima
            x = target.left; y = target.top - gap - bh
        } else { // alvo grande: balão embaixo, por cima do alvo
            x = w - bw - gap; y = h - bh - gap
        }
        x = x.coerceIn(gap, maxOf(gap, w - bw - gap))
        y = y.coerceIn(gap, maxOf(gap, h - bh - gap))
        Box(Modifier
            .offset { IntOffset(x.toInt(), y.toInt()) }
            .widthIn(max = 340.dp)
            .onSizeChanged { bsize = it }
            .graphicsLayer { alpha = if (bsize == IntSize.Zero) 0f else 1f }) {
            Boxed(fill = T.PAPER, shadow = T.SHADOW, shadowColor = T.RED, pad = 16.dp) {
                Column {
                    Label(s.title, 17f, bold = true)
                    Spacer(Modifier.height(6.dp))
                    // No último passo, se a proteção já está ligada, não manda ligar de novo.
                    val text = if (step == TOUR.size - 1 && a.serviceOn) TOUR_DONE_ON else s.text
                    Label(text, 14f, color = T.DARK)
                    Spacer(Modifier.height(14.dp))
                    val last = step == TOUR.size - 1
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("${step + 1}/${TOUR.size}", 12f, color = T.GRAY, translate = false)
                        Spacer(Modifier.weight(1f))
                        BoxButton(if (last) "Entendi" else "Próximo", a::nextTour, Modifier.width(120.dp), height = 42.dp,
                                  size = 11f, accent = true)
                    }
                }
            }
        }
    }
}
