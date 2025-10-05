package metisloop.shared.tools.db

object JdbcUrlBuilder {

    fun createJdbcUrl(host: String, port: String, dbName: String): String {
        val baseUrl = "jdbc:postgresql://$host:$port/$dbName"
        return if (isLocalhost(host)) {
            baseUrl
        } else {
            "$baseUrl?sslmode=require"
        }
    }

    private fun isLocalhost(host: String): Boolean {
        return host.equals("localhost", ignoreCase = true) || host == "127.0.0.1" || host == "::1"
    }
}
