package br.com.contasalfa.backup

internal enum class DataResetScope(val label: String, val details: String) {
    PREFERENCES("Restaurar preferências", "Redefine aparência, filtros e ferramentas. Preserva os dados financeiros e os arquivos do Kyu."),
    FINANCE("Apagar finanças e cenários", "Remove lançamentos, cartões, compromissos, metas, Reserva, cenários e aquisições. Preserva o catálogo de Compras e suas coleções."),
    ALL_LOCAL("Redefinir dados locais", "Remove dados financeiros, Compras, cenários e personalização local. As cópias ZIP externas continuam disponíveis."),
}

internal data class AppStorageUsage(val database: Long, val files: Long, val cache: Long)
