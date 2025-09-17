import com.clerk.backend_api.Clerk
import com.clerk.backend_api.models.components.User
import com.clerk.backend_api.models.operations.GetUserListRequest
import io.github.cdimascio.dotenv.dotenv

class ClerkKotlinIdiomatic {
    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            val dotenv = dotenv {
                ignoreIfMissing = true
                ignoreIfMalformed = false
            }
            // Replace with your actual Clerk secret key
            val clerkApiKey = dotenv.get("CLERK_API_KEY")

            val clerk = Clerk.builder().bearerAuth(clerkApiKey).build()

            try {
                val allUsers = clerk.getAllUsers()
                println("Fetched ${allUsers.size} users:")

                allUsers.forEach { user ->
                    val primaryEmail = user.primaryEmailAddressId().orElse("No primary email")
                    println("User ID: ${user.id()}, primary email ID: $primaryEmail")

                    // If you want to access email addresses directly:
                    user.emailAddresses().forEach { emailAddr ->
                        println(
                            "  Email: ${emailAddr.emailAddress()}, verified: ${emailAddr.verification().isPresent}"
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

/** Extension function to make getAllUsers more Kotlin-idiomatic */
fun Clerk.getAllUsers(): List<User> {
    val allUsers = mutableListOf<User>()
    var offset = 0L
    val limit = 100L

    do {
        val request = GetUserListRequest.builder().limit(limit).offset(offset).build()

        val response = users().list(request)
        val users = response.userList().orElse(emptyList())

        allUsers.addAll(users)
        offset += limit
    } while (users.size == limit.toInt())

    return allUsers
}
