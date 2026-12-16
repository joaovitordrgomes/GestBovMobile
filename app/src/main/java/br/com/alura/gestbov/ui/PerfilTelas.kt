package br.com.alura.gestbov.ui

import br.com.alura.gestbov.ui.theme.Aparencia

/**
 * O que cada cargo vê no app. Quem tem menos permissão vê menos coisa: a tela fica mais
 * curta e direta. Vem do cargo do login, ninguém configura nada.
 *
 * | Tela / ação            | Completo (admin, gerente, pecuarista) | Veterinário | Peão (operador) |
 * |------------------------|:---:|:---:|:---:|
 * | Manejo sanitário       |  ✓  |  ✓  |  ✓  |
 * | Pesagem                |  ✓  |     |  ✓  |
 * | Mover lote/pasto       |  ✓  |     |  ✓  |
 * | Conferência no curral  |  ✓  |  ✓  |  ✓  |
 * | Anotações de campo     |  ✓  |  ✓  |  ✓  |
 * | Lista de animais       |  ✓  |  ✓  |  ✓  |
 * | Cadastrar animal       |  ✓  |     |  ✓  |
 * | Editar a ficha         |  ✓  |     |     |
 * | Excluir animal         | admin/gerente |  |  |
 * | Histórico              |  ✓  |  ✓  |     |
 * | Alertas (sino)         |  ✓  |  ✓  |     |
 * | Resumo do rebanho/dia  |  ✓  |  ✓  |     |
 *
 * Cargo desconhecido ou vazio = Completo (não esconde nada de quem pode precisar).
 * Isto só arruma a tela: o que cada cargo pode GRAVAR quem decide é o servidor.
 */
enum class PerfilTelas(val rotulo: String) {
    COMPLETO("Completo (gerente)"),
    VETERINARIO("Veterinário"),
    CAMPO("Peão (operador)");

    val pesagem: Boolean get() = this != VETERINARIO
    val mover: Boolean get() = this != VETERINARIO
    val manejo: Boolean get() = true
    val conferencia: Boolean get() = true
    val anotacoes: Boolean get() = true
    /** O peão cadastra no curral (é para isso que o app existe). */
    val cadastrar: Boolean get() = this != VETERINARIO
    val editarFicha: Boolean get() = this == COMPLETO
    val historico: Boolean get() = this != CAMPO
    val alertas: Boolean get() = this != CAMPO
    val resumo: Boolean get() = this != CAMPO
}

/** Perfil que o cargo do login tem de verdade. */
fun perfilDoCargo(cargo: String?): PerfilTelas = when (cargo?.trim()?.lowercase()) {
    "operador", "peao", "peão", "vaqueiro", "campeiro" -> PerfilTelas.CAMPO
    "veterinario", "veterinário", "vet" -> PerfilTelas.VETERINARIO
    else -> PerfilTelas.COMPLETO
}

/**
 * Perfil usado nas telas: o do cargo. Quem tem o Completo pode escolher "Ver como"
 * (Configurações > Avançado) para conferir o que a equipe enxerga; os outros não trocam.
 */
fun perfilTelas(cargo: String?): PerfilTelas {
    val real = perfilDoCargo(cargo)
    if (real != PerfilTelas.COMPLETO) return real
    return PerfilTelas.entries.firstOrNull { it.name == Aparencia.verComo } ?: PerfilTelas.COMPLETO
}

/** true = só as telas de campo (compatibilidade com o código que já usava isso). */
fun modoCampo(cargo: String?): Boolean = perfilTelas(cargo) == PerfilTelas.CAMPO

/** true = o cargo de verdade é de campo (peão). */
fun cargoDeCampo(cargo: String?): Boolean = perfilDoCargo(cargo) == PerfilTelas.CAMPO
