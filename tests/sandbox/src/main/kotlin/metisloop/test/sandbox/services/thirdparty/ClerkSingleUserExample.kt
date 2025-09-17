package metisloop.test.sandbox.services.thirdparty

import com.clerk.backend_api.Clerk
import com.clerk.backend_api.models.components.User
import com.clerk.backend_api.models.operations.GetUserResponse
import io.github.cdimascio.dotenv.dotenv

class ClerkSingleUserExample {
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

            val userId = "user_32pgVpiyBULfpjGHc0RnGauTzaw" // Replace with actual user ID

            try {
                val user = clerk.getUser(userId)
                if (user != null) {
                    println("Found user:")
                    println("User ID: ${user.id()}")
                    println("Username: ${user.username().orElse("No username")}")
                    println("First Name: ${user.firstName().orElse("No first name")}")
                    println("Last Name: ${user.lastName().orElse("No last name")}")
                    println(
                        "Primary Email ID: ${user.primaryEmailAddressId().orElse("No primary email")}"
                    )

                    // Print all email addresses
                    user.emailAddresses().forEach { emailAddr ->
                        println(
                            "Email: ${emailAddr.emailAddress()}, verified: ${emailAddr.verification().isPresent}"
                        )
                    }
                } else {
                    println("User not found")
                }
            } catch (e: Exception) {
                println("Error retrieving user: ${e.message}")
                e.printStackTrace()
            }
        }
    }
}

/** Extension function to get a single user by ID */
fun Clerk.getUser(userId: String): User? {
    return try {
        val response: GetUserResponse = users().get(userId)
        response.user().orElse(null)
    } catch (e: Exception) {
        println("Failed to retrieve user with ID: $userId - ${e.message}")
        null
    }
}
