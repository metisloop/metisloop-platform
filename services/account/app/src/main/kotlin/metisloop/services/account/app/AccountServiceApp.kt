package metisloop.services.account.app

import com.clerk.backend_api.Clerk
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.account.app.AccountConst.Config.APP_CONFIG
import metisloop.services.account.app.api.AccountService
import metisloop.services.account.app.api.verticles.AuthUserCache
import metisloop.services.account.app.api.verticles.GetOrganization
import metisloop.services.account.app.api.verticles.GetUser
import metisloop.services.account.app.api.verticles.ListOrganizationUsers
import metisloop.services.account.app.api.verticles.LoginUser
import metisloop.services.account.app.api.verticles.UpdateOrganization
import metisloop.services.account.app.api.verticles.UpdateUser
import metisloop.services.account.db.AccountDaoFactory
import metisloop.services.account.db.AccountDbConst
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.lib.service.ServiceAuthInterceptor
import metisloop.shared.lib.service.ServiceRouter
import metisloop.shared.tools.db.DbMigrator

class AccountServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    var clerkFactory: () -> Clerk = {
        val clerkApiKey =
            System.getenv("CLERK_API_KEY")
                ?: throw IllegalStateException("CLERK_API_KEY environment variable is required")
        Clerk.builder().bearerAuth(clerkApiKey).build()
    }

    override fun beforeApp(cfg: JsonObject) {
        val dbSchema = AccountDbConst.SCHEMA
        logger.info("Starting migration for schema $dbSchema")
        val jdbcUrl = cfg.getString(SharedConst.Env.JDBC_URL)
        val jdbcUser = cfg.getString(SharedConst.Env.JDBC_USER)
        val jdbcPassword = cfg.getString(SharedConst.Env.JDBC_PASSWORD)
        val dbMigrator = DbMigrator(jdbcUrl, jdbcUser, jdbcPassword, dbSchema)
        dbMigrator.migrate()
        logger.info("Database migration completed for schema $dbSchema")
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = AccountDaoFactory(dslContext)
        val clerk = clerkFactory()

        builder.apply {
            addWorker { AuthUserCache(clerk) }
            addWorker { LoginUser(daoFactory) }
            addWorker { GetUser(daoFactory) }
            addWorker { UpdateUser(daoFactory) }
            addWorker { GetOrganization(daoFactory) }
            addWorker { UpdateOrganization(daoFactory) }
            addWorker { ListOrganizationUsers(daoFactory) }

            val ignoreMethod = listOf("metisloop.services.account.api.AccountGateway/LoginUser")
            addGrpcInterceptor(ServiceAuthInterceptor(ignoreMethod))

            val router = ServiceRouter(vertx)
            addGrpcService(AccountService(router))
        }
    }
}

fun main() {
    AccountServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
