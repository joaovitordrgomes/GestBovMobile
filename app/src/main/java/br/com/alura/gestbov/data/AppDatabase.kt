package br.com.alura.gestbov.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Animal::class, Lote::class, Evento::class, Fornecedor::class,
        AplicacaoPendente::class, PesagemPendente::class, SessaoPesagemEntity::class,
        AnotacaoCampo::class, TransferenciaPendente::class, EdicaoPendente::class,
        FotoPesagem::class, PesadoDoDia::class
    ],
    version = 23,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun animalDao(): AnimalDao
    abstract fun loteDao(): LoteDao
    abstract fun eventoDao(): EventoDao
    abstract fun fornecedorDao(): FornecedorDao
    abstract fun aplicacaoPendenteDao(): AplicacaoPendenteDao
    abstract fun pesagemPendenteDao(): PesagemPendenteDao
    abstract fun sessaoPesagemDao(): SessaoPesagemDao
    abstract fun anotacaoCampoDao(): AnotacaoCampoDao
    abstract fun transferenciaPendenteDao(): TransferenciaPendenteDao
    abstract fun edicaoPendenteDao(): EdicaoPendenteDao
    abstract fun fotoPesagemDao(): FotoPesagemDao
    abstract fun pesadoDoDiaDao(): PesadoDoDiaDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
            CREATE TABLE IF NOT EXISTS lotes (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                fazendaId TEXT NOT NULL,
                nome TEXT NOT NULL
            )
            """
                )

                db.execSQL(
                    """
            CREATE UNIQUE INDEX IF NOT EXISTS
            index_lotes_fazendaId_nome
            ON lotes(fazendaId, nome)
            """
                )

                // Recupera os lotes que já existem nos animais.
                db.execSQL(
                    """
            INSERT OR IGNORE INTO lotes (fazendaId, nome)
            SELECT DISTINCT fazendaId, TRIM(lote)
            FROM animais
            WHERE TRIM(lote) != ''
            """
                )
            }
        }

        /**
         * v3 -> v4: campos novos do site (nome, pasto, protocolo de entrada,
         * observações e data de nascimento). ALTER TABLE preserva todos os dados.
         */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE animais ADD COLUMN nome TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE animais ADD COLUMN pasto TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "ALTER TABLE animais ADD COLUMN protocoloEntrada TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL("ALTER TABLE animais ADD COLUMN observacoes TEXT NOT NULL DEFAULT ''")
                // dataNascimento é opcional (Long?): coluna anulável, sem DEFAULT.
                db.execSQL("ALTER TABLE animais ADD COLUMN dataNascimento INTEGER")
            }
        }

        /**
         * v4 -> v5: liga o animal do aparelho com o do banco da fazenda
         * (remotoId = id lá na base). ALTER TABLE preserva todos os dados.
         */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE animais ADD COLUMN remotoId TEXT")
            }
        }

        /**
         * v5 -> v6: tabela do histórico (manejos, cadastros, pesagens, saídas e
         * transferências). Só cria tabela nova: nenhum dado existente é mexido.
         */
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
            CREATE TABLE IF NOT EXISTS eventos (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                fazendaId TEXT NOT NULL,
                tipo TEXT NOT NULL,
                brinco TEXT NOT NULL,
                titulo TEXT NOT NULL,
                detalhe TEXT,
                dataHora INTEGER NOT NULL,
                comHora INTEGER NOT NULL
            )
            """
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_eventos_fazendaId_dataHora " +
                            "ON eventos(fazendaId, dataHora)"
                )
            }
        }

        /** v6 -> v7: eventos ganham remotoId (id na base) com índice único por fazenda. */
        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE eventos ADD COLUMN remotoId TEXT")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_eventos_fazendaId_remotoId " +
                            "ON eventos(fazendaId, remotoId)"
                )
            }
        }

        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
            CREATE TABLE IF NOT EXISTS fornecedores (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                fazendaId TEXT NOT NULL,
                nome TEXT NOT NULL
            )
        """.trimIndent())

                db.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS
            index_fornecedores_fazendaId_nome
            ON fornecedores(fazendaId, nome)
        """.trimIndent())

                db.execSQL("""
            ALTER TABLE animais
            ADD COLUMN fornecedorId INTEGER
        """.trimIndent())
            }
        }

        /** v8 -> v9: fila de aplicações de manejo feitas sem internet. */
        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS aplicacoes_pendentes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fazendaId TEXT NOT NULL,
                        animalId INTEGER NOT NULL,
                        brinco TEXT NOT NULL,
                        itemId TEXT NOT NULL,
                        itemNome TEXT NOT NULL,
                        dose REAL NOT NULL,
                        dataMillis INTEGER NOT NULL,
                        observacao TEXT NOT NULL,
                        criadoEm INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_aplicacoes_pendentes_fazendaId " +
                            "ON aplicacoes_pendentes(fazendaId)"
                )
            }
        }

        /** v9 -> v10: código único por aplicação offline (evita duplicar no reenvio). */
        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE aplicacoes_pendentes ADD COLUMN chave TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE aplicacoes_pendentes ADD COLUMN talvezEnviada INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v10 -> v11: fila de pesagens feitas no curral (animal já na base), com ou sem internet. */
        internal val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pesagens_pendentes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fazendaId TEXT NOT NULL,
                        animalId INTEGER NOT NULL,
                        brinco TEXT NOT NULL,
                        peso REAL NOT NULL,
                        dataMillis INTEGER NOT NULL,
                        criadoEm INTEGER NOT NULL,
                        chave TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_pesagens_pendentes_fazendaId " +
                            "ON pesagens_pendentes(fazendaId)"
                )
            }
        }

        /** v11 -> v12: pesagem na fila lembra se um envio ficou sem resposta (evita duplicar no reenvio). */
        internal val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE pesagens_pendentes ADD COLUMN talvezEnviada INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** v12 -> v13: rascunho local da sessão de pesagem em andamento. */
        internal val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sessoes_pesagem (
                        id INTEGER NOT NULL PRIMARY KEY,
                        pesagensJson TEXT NOT NULL,
                        lote TEXT,
                        atualizadoEm INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /** v13 -> v14: anotações de campo (animal doente, bicheira...) na fila de envio para a base. */
        internal val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS anotacoes_campo (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        fazendaId TEXT NOT NULL,
                        animalId INTEGER,
                        brinco TEXT,
                        tipo TEXT NOT NULL,
                        urgente INTEGER NOT NULL,
                        observacao TEXT NOT NULL,
                        dataMillis INTEGER NOT NULL,
                        criadoEm INTEGER NOT NULL,
                        chave TEXT NOT NULL DEFAULT '',
                        enviadaEm INTEGER,
                        talvezEnviada INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_anotacoes_campo_fazendaId_criadoEm " +
                            "ON anotacoes_campo(fazendaId, criadoEm)"
                )
            }
        }

        /** v14 -> v15: anotação recusada pela base guarda o motivo (e não é reenviada igual). */
        internal val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE anotacoes_campo ADD COLUMN erroEnvio TEXT")
            }
        }

        /** v15 -> v16: fila de transferências de lote/pasto feitas sem internet (mover vários). */
        internal val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `transferencias_pendentes` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`fazendaId` TEXT NOT NULL, `animalId` INTEGER NOT NULL, " +
                            "`brinco` TEXT NOT NULL, `lote` TEXT, `pasto` TEXT, " +
                            "`criadoEm` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transferencias_pendentes_fazendaId` " +
                            "ON `transferencias_pendentes` (`fazendaId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_transferencias_pendentes_animalId` " +
                            "ON `transferencias_pendentes` (`animalId`)"
                )
            }
        }

        /** v16 -> v17: fila de edições feitas pela ficha sem internet. */
        internal val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `edicoes_pendentes` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`fazendaId` TEXT NOT NULL, `animalId` INTEGER NOT NULL, " +
                            "`brinco` TEXT NOT NULL, `criadoEm` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_edicoes_pendentes_fazendaId` " +
                            "ON `edicoes_pendentes` (`fazendaId`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_edicoes_pendentes_animalId` " +
                            "ON `edicoes_pendentes` (`animalId`)"
                )
            }
        }

        /** Edição na fila lembra se a categoria foi trocada (só então ela vai no PATCH). */
        internal val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `edicoes_pendentes` ADD COLUMN `categoriaAlterada` INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        /** Animal ligado a uma compra do site (cadastro em duas etapas). */
        internal val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `animais` ADD COLUMN `compraId` TEXT")
            }
        }

        /** Peso de entrada do animal (quebra de transporte da compra). */
        internal val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `animais` ADD COLUMN `pesoEntrada` REAL")
            }
        }

        /** v20 -> v21: fotos (opcionais) tiradas na pesagem. Só cria tabela nova. */
        internal val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `fotos_pesagem` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`fazendaId` TEXT NOT NULL, `animalId` INTEGER NOT NULL, " +
                            "`brinco` TEXT NOT NULL, `posicao` TEXT NOT NULL, `arquivo` TEXT NOT NULL, " +
                            "`chave` TEXT NOT NULL, `tiradaEm` INTEGER NOT NULL, `peso` REAL, " +
                            "`pesagemChave` TEXT, `pesagemId` TEXT, `animalRemotoId` TEXT, " +
                            "`semPesagem` INTEGER NOT NULL, `estado` TEXT NOT NULL, `erroEnvio` TEXT, " +
                            "`tentativas` INTEGER NOT NULL, `proximaTentativaEm` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_fotos_pesagem_chave` " +
                            "ON `fotos_pesagem` (`chave`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_fotos_pesagem_fazendaId_estado` " +
                            "ON `fotos_pesagem` (`fazendaId`, `estado`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_fotos_pesagem_pesagemChave` " +
                            "ON `fotos_pesagem` (`pesagemChave`)"
                )
            }
        }

        /** v21 -> v22: animais pesados recentemente, para a foto depois da pesagem. Só cria tabela nova. */
        internal val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pesados_do_dia` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`fazendaId` TEXT NOT NULL, `animalId` INTEGER NOT NULL, " +
                            "`brinco` TEXT NOT NULL, `peso` REAL NOT NULL, `pesadoEm` INTEGER NOT NULL, " +
                            "`pesagemChave` TEXT, `pesagemId` TEXT, `animalRemotoId` TEXT)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_pesados_do_dia_fazendaId_animalId` " +
                            "ON `pesados_do_dia` (`fazendaId`, `animalId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pesados_do_dia_pesagemChave` " +
                            "ON `pesados_do_dia` (`pesagemChave`)"
                )
            }
        }

        /** v22 -> v23: inclinação do celular em cada foto. Só acrescenta duas colunas, vazias nas fotos antigas. */
        internal val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `fotos_pesagem` ADD COLUMN `inclinacao` REAL")
                db.execSQL("ALTER TABLE `fotos_pesagem` ADD COLUMN `rotacao` REAL")
            }
        }

        /** Todas as migrações, em ordem (o teste de migração usa a mesma lista do app). */
        internal val MIGRACOES: Array<Migration> by lazy {
            arrayOf(
                MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
                MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
                MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15,
                MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19,
                MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23
            )
        }

        /** Só para testes: usa um banco em memória no lugar do gestbov.db real (null volta ao normal). */
        @androidx.annotation.VisibleForTesting
        fun usarEmTestes(db: AppDatabase?) {
            synchronized(this) { INSTANCE = db }
        }

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gestbov.db"
                )
                    // Migrações registradas preservam os dados do usuário.
                    // Sem fallback destrutivo: nunca apagamos os dados do usuário automaticamente.
                    .addMigrations(*MIGRACOES)
                    // Única exceção: o banco v1 (de antes das migrações) não tem caminho
                    // e faria o app fechar ao abrir. Só ele é recriado; os dados voltam da base.
                    .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}