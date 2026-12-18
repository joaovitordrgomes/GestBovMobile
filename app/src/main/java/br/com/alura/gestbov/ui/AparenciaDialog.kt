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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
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
    loginValidoAte: Long? = null,
    /** Gerente/admin: mostra o "Ver o app como" (os outros cargos não trocam). */
    podeVerComoCampo: Boolean = false,
    /** Não usados: bastão e balança ficam no card da tela inicial (tirados daqui a pedido). */
    bastao: br.com.alura.gestbov.bastao.BastaoBluetooth? = null,
    balanca: br.com.alura.gestbov.balanca.BalancaBluetooth? = null,
    onAbrirEquipamentos: (() -> Unit)? = null
) {
    // Só o dia a dia fica à vista; o resto mora em "Avançado" (fechado ao abrir)
    var avancadoAberto by remember { mutableStateOf(false) }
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

                // ---- voz
                LinhaSwitch(
                    titulo = "Narrador por voz",
                    descricao = "A voz fala o brinco lido, o peso e os avisos (como carência), " +
                            "para você não precisar olhar a tela.",
                    marcado = Aparencia.falarPesagem,
                    onMudar = Aparencia::definirFalarPesagem
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Border)

                // ---- avançado
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .toggleable(value = avancadoAberto, onValueChange = { avancadoAberto = it }, role = Role.Button),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Avançado", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            "Contraste, envio, ajuda, tempo para desfazer, backup e conta",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    androidx.compose.material3.Icon(
                        imageVector = if (avancadoAberto) androidx.compose.material.icons.Icons.Outlined.ExpandLess
                        else androidx.compose.material.icons.Icons.Outlined.ExpandMore,
                        contentDescription = if (avancadoAberto) "Fechar avançado" else "Abrir avançado",
                        tint = AccentText
                    )
                }

                if (avancadoAberto) {
                    OpcoesAvancadas(
                        podeVerComoCampo = podeVerComoCampo,
                        loginValidoAte = loginValidoAte,
                        onRestaurarBackup = onRestaurarBackup
                    )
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

/** O que fica em "Avançado": muda pouco e quase ninguém mexe no dia a dia. */
@Composable
private fun OpcoesAvancadas(
    podeVerComoCampo: Boolean,
    loginValidoAte: Long?,
    onRestaurarBackup: (() -> Unit)?
) {
    val contexto = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            titulo = "Enviar com o app fechado",
            descricao = "Quando a internet voltar, o que ficou no celular sobe sozinho, mesmo com o app fechado.",
            marcado = Aparencia.envioSegundoPlano,
            onMudar = { ligado ->
                Aparencia.definirEnvioSegundoPlano(ligado)
                // desligou: cancela o que estava agendado (ligar agenda ao sair do app)
                if (!ligado) {
                    EnvioSegundoPlano.cancelar(contexto)
                    EnvioFotosSegundoPlano.cancelar(contexto)
                }
            }
        )
        LinhaSwitch(
            titulo = "Enviar fotos pelos dados móveis",
            descricao = "Desligado, as fotos da pesagem só sobem no Wi-Fi. Ligado, gastam o pacote de " +
                    "internet do celular. As pesagens sobem em qualquer internet.",
            marcado = Aparencia.fotosDadosMoveis,
            onMudar = Aparencia::definirFotosDadosMoveis
        )
        LinhaSwitch(
            titulo = "Avisar dados não enviados",
            descricao = "Notificação quando algo fica só no celular por mais de 1 dia.",
            marcado = Aparencia.avisoParados,
            onMudar = Aparencia::definirAvisoParados
        )
        LinhaSwitch(
            titulo = "Avisar recusas da base",
            descricao = "Notificação quando uma pesagem, foto, aplicação, cadastro ou anotação não entra na base.",
            marcado = Aparencia.avisoRecusas,
            onMudar = Aparencia::definirAvisoRecusas
        )
        LinhaSwitch(
            titulo = "Avisar fim da carência",
            descricao = "Notificação quando animais saem da carência e ficam liberados para venda/abate.",
            marcado = Aparencia.avisoCarencia,
            onMudar = Aparencia::definirAvisoCarencia
        )
        LinhaSwitch(
            titulo = "Botão de ajuda (?)",
            descricao = "O \"?\" que flutua nas telas. Para tirar, arraste até a lixeira; aqui ele volta.",
            marcado = Aparencia.botaoAjuda,
            onMudar = Aparencia::definirBotaoAjuda
        )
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

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Border)
        Text("Tempo para desfazer", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(
            text = "Quanto tempo você tem para desfazer uma pesagem ou aplicação antes de gravar. Com luva, mais tempo ajuda.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Aparencia.OPCOES_SEGUNDOS_DESFAZER.forEach { s ->
            OpcaoSegundos(s, Aparencia.segundosDesfazer) { Aparencia.definirSegundosDesfazer(it) }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Border)
        Text("Peso de saída (abate)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(
            text = "A ficha do animal usa este peso para prever quando ele fica pronto para o abate.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            androidx.compose.material3.OutlinedButton(
                onClick = { Aparencia.definirPesoAbate(Aparencia.pesoAbateKg - 10) },
                enabled = Aparencia.pesoAbateKg > Aparencia.PESO_ABATE_MINIMO,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("− 10", color = AccentText) }
            Text("${Aparencia.pesoAbateKg} kg", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            androidx.compose.material3.OutlinedButton(
                onClick = { Aparencia.definirPesoAbate(Aparencia.pesoAbateKg + 10) },
                enabled = Aparencia.pesoAbateKg < Aparencia.PESO_ABATE_MAXIMO,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("+ 10", color = AccentText) }
        }

        if (podeVerComoCampo) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Border)
            Text("Ver o app como", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(
                "Mostra as telas como cada cargo vê, para conferir o que a equipe enxerga.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            val atual = PerfilTelas.entries.firstOrNull { it.name == Aparencia.verComo } ?: PerfilTelas.COMPLETO
            PerfilTelas.entries.forEach { p ->
                OpcaoTexto(p.rotulo, selecionado = p == atual) {
                    Aparencia.definirVerComo(if (p == PerfilTelas.COMPLETO) "" else p.name)
                }
            }
        }

        if (onRestaurarBackup != null) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Border)
            Text("Backup dos pendentes", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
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
    }
}

@Composable
private fun OpcaoTexto(rotulo: String, selecionado: Boolean, aoEscolher: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selecionado, onClick = aoEscolher, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selecionado,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = AccentIcon, unselectedColor = TextSecondary)
        )
        Spacer(Modifier.width(12.dp))
        Text(text = rotulo, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
    }
}
