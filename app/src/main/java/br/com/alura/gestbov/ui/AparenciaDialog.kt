package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary

/**
 * "Aparência e uso": tamanho da letra, alto contraste (leitura no sol) e o salvamento
 * automático ao ler o bastão. Tudo vale na hora e fica guardado no celular.
 */
@Composable
fun AparenciaDialog(
    onFechar: () -> Unit,
    /** Abre o seletor de arquivo para trazer de volta um backup de pendentes. null = sem o botão. */
    onRestaurarBackup: (() -> Unit)? = null,
    onSair: (() -> Unit)? = null,
    /** Até quando vale o login (30 dias, renovado a cada uso). null = não mostra. */
    loginValidoAte: Long? = null
) {
    // O tamanho da letra só vale ao fechar: mudar a escala com a janela aberta refaz o
    // app inteiro por baixo e o diálogo "pisca". Aqui só o texto de exemplo muda.
    var escolhida by remember { mutableFloatStateOf(Aparencia.escalaFonte) }
    val fechar = {
        if (escolhida != Aparencia.escalaFonte) Aparencia.definirEscalaFonte(escolhida)
        onFechar()
    }
    AlertDialogPadrao(
        onDismissRequest = fechar,
        title = { Text("Configurações", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Tamanho da letra",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                OpcaoFonte("Normal", Aparencia.FONTE_NORMAL, escolhida) { escolhida = it }
                OpcaoFonte("Grande", Aparencia.FONTE_GRANDE, escolhida) { escolhida = it }
                OpcaoFonte("Muito grande", Aparencia.FONTE_MUITO_GRANDE, escolhida) { escolhida = it }

                // exemplo no tamanho escolhido (o resto do diálogo não muda de tamanho)
                val dens = LocalDensity.current
                val densExemplo = Density(
                    density = dens.density,
                    fontScale = dens.fontScale / Aparencia.escalaFonte * escolhida
                )
                CompositionLocalProvider(LocalDensity provides densExemplo) {
                    Text(
                        text = "Assim fica o texto do app.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .heightIn(min = 40.dp)
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Border
                )

                LinhaSwitch(
                    titulo = "Alto contraste",
                    descricao = "Letras e bordas mais fortes, para ler no sol.",
                    marcado = Aparencia.altoContraste,
                    onMudar = Aparencia::definirAltoContraste
                )
                LinhaSwitch(
                    titulo = "Salvar ao ler o bastão",
                    descricao = "No cadastro, com o brinco digitado, ler o chip salva o animal e abre o próximo.",
                    marcado = Aparencia.salvarAoLerBastao,
                    onMudar = Aparencia::definirSalvarAoLerBastao
                )
                LinhaSwitch(
                    titulo = "Narrador por voz",
                    descricao = "A voz fala o que o bastão leu, para você não precisar olhar a tela: " +
                            "na pesagem (“brinco 1234, 412 quilos”), no manejo sanitário (brinco lido, " +
                            "repetido ou não cadastrado, e o resultado) e nos animais (dados do animal e carência). " +
                            "Precisa da voz em português instalada no Android.",
                    marcado = Aparencia.falarPesagem,
                    onMudar = Aparencia::definirFalarPesagem
                )

                LinhaSwitch(
                    titulo = "Botão de ajuda (?)",
                    descricao = "O botão \"?\" que flutua nas telas. Para tirar, arraste ele até a lixeira " +
                            "que aparece embaixo; aqui ele volta.",
                    marcado = Aparencia.botaoAjuda,
                    onMudar = Aparencia::definirBotaoAjuda
                )
                val contexto = LocalContext.current
                // avisos do Android (bastão/balança conectados): bloqueados = oferece ativar
                if (!PermissaoNotificacoes.ativas(contexto)) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Text("Avisos do app desligados", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "O Android está escondendo o aviso de bastão e balança conectados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        TextButton(
                            onClick = { PermissaoNotificacoes.abrirConfiguracoes(contexto) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Ativar avisos", color = AccentText) }
                    }
                }
                LinhaSwitch(
                    titulo = "Enviar com o app fechado",
                    descricao = "Quando a internet voltar, o que ficou no celular (pesagens, aplicações, " +
                            "anotações, trocas de lote e cadastros) sobe sozinho, mesmo com o app fechado. " +
                            "Precisa ter entrado com \"Manter conectado\".",
                    marcado = Aparencia.envioSegundoPlano,
                    onMudar = { ligado ->
                        Aparencia.definirEnvioSegundoPlano(ligado)
                        // desligou: cancela o que estava agendado (ligar agenda ao sair do app)
                        if (!ligado) EnvioSegundoPlano.cancelar(contexto)
                    }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Border
                )
                Text(
                    text = "Tempo para desfazer",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Depois de ler o brinco e o peso (ou de finalizar uma aplicação), " +
                            "o registro só é gravado depois desse tempo. Com luva, mais tempo ajuda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Aparencia.OPCOES_SEGUNDOS_DESFAZER.forEach { s ->
                    OpcaoSegundos(s, Aparencia.segundosDesfazer) { Aparencia.definirSegundosDesfazer(it) }
                }

                if (loginValidoAte != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Border)
                    Text("Conta", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = "Conectado até " + java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.forLanguageTag("pt-BR"))
                            .format(java.util.Date(loginValidoAte)) + ". Cada vez que você usa o app, conta mais 30 dias.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                if (onRestaurarBackup != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = Border
                    )
                    Text(
                        text = "Backup dos pendentes",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "O que ainda não subiu fica copiado em Downloads/GestBov. " +
                                "Reinstalou o app? Restaure o arquivo para não perder nada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    TextButton(
                        onClick = onRestaurarBackup,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Restaurar backup", color = AccentText) }
                }
            }
        },
        confirmButton = {
            LinhaQuebravel(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween) {
                if (onSair != null) {
                    TextButton(
                        onClick = onSair,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Sair da conta", color = MaterialTheme.colorScheme.error) }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(
                    onClick = fechar,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Pronto", color = AccentText) }
            }
        }
    )
}

@Composable
private fun OpcaoFonte(rotulo: String, escala: Float, escolhida: Float, aoEscolher: (Float) -> Unit) {
    val selecionado = escolhida == escala
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(
                selected = selecionado,
                onClick = { aoEscolher(escala) },
                role = Role.RadioButton
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selecionado,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = AccentIcon,
                unselectedColor = TextSecondary
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = rotulo,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )
    }
}

@Composable
private fun OpcaoSegundos(segundos: Int, escolhido: Int, aoEscolher: (Int) -> Unit) {
    val selecionado = escolhido == segundos
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(
                selected = selecionado,
                onClick = { aoEscolher(segundos) },
                role = Role.RadioButton
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selecionado,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = AccentIcon,
                unselectedColor = TextSecondary
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "$segundos segundos",
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )
    }
}

/** Linha grande (fácil de tocar com luva) com título, explicação e chave liga/desliga. */
@Composable
fun LinhaSwitch(
    titulo: String,
    descricao: String,
    marcado: Boolean,
    onMudar: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = marcado, onValueChange = onMudar, role = Role.Switch)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = descricao,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = marcado,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnBrand,
                checkedTrackColor = PrimaryGreen,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Border
            )
        )
    }
}
