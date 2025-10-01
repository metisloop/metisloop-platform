package metisloop.services.interview.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.interview.app.InterviewConst.Config.APP_CONFIG
import metisloop.services.interview.app.api.InterviewService
import metisloop.services.interview.app.api.verticles.AddPersona
import metisloop.services.interview.app.api.verticles.CreateSession
import metisloop.services.interview.app.api.verticles.GetSession
import metisloop.services.interview.app.api.verticles.RemovePersona
import metisloop.services.interview.app.api.verticles.SendMessage
import metisloop.services.interview.app.api.verticles.StreamSession
import metisloop.services.interview.db.InterviewDaoFactory
import metisloop.services.interview.db.InterviewDbConst
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.lib.service.ServiceAuthInterceptor
import metisloop.shared.lib.service.ServiceRouter
import metisloop.shared.tools.db.DbMigrator

class InterviewServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        DbMigrator.of(cfg, InterviewDbConst.SCHEMA).migrate()
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = InterviewDaoFactory(dslContext)

        val flowServiceClient = registerClient { FlowServiceClient(vertx, cfg) }

        val interviewContext = InterviewContext(flowServiceClient, daoFactory)

        builder.apply {
            addWorker { CreateSession(interviewContext) }
            addWorker { GetSession(interviewContext) }
            addWorker { AddPersona(interviewContext) }
            addWorker { RemovePersona(interviewContext) }
            addWorker { SendMessage(interviewContext) }
            addWorker { StreamSession(interviewContext) }

            addGrpcInterceptor(ServiceAuthInterceptor(emptyList()))

            val router = ServiceRouter(vertx)
            addGrpcService(InterviewService(router))
        }
    }
}

fun main() {
    InterviewServiceApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class InterviewContext(
    val flowServiceClient: FlowServiceClient,
    val daoFactory: InterviewDaoFactory,
)
