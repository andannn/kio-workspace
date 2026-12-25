import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.auth.migration.doMigration
import kotlin.system.exitProcess

fun main() = runPollEventLoop(Select) {
    val success = doMigration()
    if (!success) exitProcess(1)
}
