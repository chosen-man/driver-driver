package com.ubercharged.driverdriver

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

data class PendingLogin(val code: GitHubDeviceCode, val expires: Long, val next: Long) {
    fun encode() = JSONObject().put("device",code.deviceCode).put("user",code.userCode)
        .put("interval",code.interval).put("expires",expires).put("next",next).toString()

    fun later(now:Long, slow:Boolean):PendingLogin {
        val seconds = code.interval.coerceAtLeast(5) + if(slow) 5 else 0
        return copy(code=code.copy(interval=seconds),next=now+seconds*1000L)
    }

    companion object {
        fun decode(value:String):PendingLogin {
            val json=JSONObject(value)
            val code=GitHubDeviceCode(json.getString("device"),json.getString("user"),
                "https://github.com/login/device",0,json.getInt("interval"))
            return PendingLogin(code,json.getLong("expires"),json.getLong("next"))
        }
    }
}

data class LoginStatus(val code:GitHubDeviceCode?=null, val busy:Boolean=false, val message:String?=null,
                       val user:String?=null, val failed:Boolean=false)

// One poller per app process. An activity can disappear while GitHub is in the foreground.
class SignIn(context:Context) {
    private val store=GitHubAuthStore(context.applicationContext)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val auth=GitHubDeviceAuth(BuildConfig.GITHUB_CLIENT_ID)
    val state=MutableStateFlow(LoginStatus())
    private var job: Job?=null

    fun start() = runLogin(true)
    fun resume() { if(store.hasPending()) runLogin(false) }

    fun checkApproval() {
        if (job?.isActive==true) {
            if (state.value.busy) state.value=state.value.copy(message="Checking at GitHub’s next allowed interval…")
        } else resume()
    }

    fun cancel() {
        job?.cancel()
        store.rememberPending(null)
        state.value=LoginStatus(message="GitHub sign-in cancelled.")
    }

    fun acknowledge() {
        if(!state.value.busy) state.value=LoginStatus()
    }

    private fun runLogin(fresh:Boolean) {
        if(job?.isActive==true) return
        job=scope.launch {
            try {
                var pending=if(fresh) {
                    state.value=LoginStatus(busy=true,message="Requesting a GitHub code…")
                    val code=withContext(Dispatchers.IO) { auth.begin() }
                    val now=System.currentTimeMillis()
                    PendingLogin(code,now+code.expiresIn*1000L,now).later(now,false)
                } else withContext(Dispatchers.IO) { store.pending() } ?: error("Saved sign-in could not be resumed. Request another code.")
                state.value=LoginStatus(pending.code,true,"Waiting for GitHub approval…")
                while(isActive) {
                    store.rememberPending(pending)
                    delay((minOf(pending.expires,pending.next)-System.currentTimeMillis()).coerceAtLeast(0L))
                    check(System.currentTimeMillis()<pending.expires) { "GitHub code expired. Request another code." }
                    val request=pending
                    pending=request.later(System.currentTimeMillis(),false)
                    store.rememberPending(pending)
                    val response=try {
                        withContext(Dispatchers.IO) { auth.poll(request.code) }
                    } catch(e:java.io.IOException) {
                        state.value=LoginStatus(request.code,true,"Connection interrupted. Retrying automatically…")
                        pending=request.later(System.currentTimeMillis(),false)
                        continue
                    }
                    val token=response.optString("access_token")
                    if(token.isNotBlank() && token!="null") {
                        val user=withContext(Dispatchers.IO) {
                            try { auth.loadUser(token) } catch (e:java.io.IOException) {
                                delay(1500)
                                auth.loadUser(token)
                            }
                        }
                        store.finish(token,user)
                        state.value=LoginStatus(user=user,message="Signed in as @$user.")
                        return@launch
                    }
                    val slow=when(response.optString("error")) {
                        "authorization_pending" -> false
                        "slow_down" -> true
                        "access_denied" -> error("GitHub authorization declined.")
                        "expired_token" -> error("GitHub code expired. Request another code.")
                        else -> error("GitHub could not verify this code.")
                    }
                    pending=request.later(System.currentTimeMillis(),slow)
                    state.value=LoginStatus(pending.code,true,"Waiting for approval. Checking every ${pending.code.interval}s.")
                }
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) {
                store.rememberPending(null)
                state.value=LoginStatus(message=if(e is IllegalStateException) e.message else "Could not connect to GitHub. Try again.",failed=true)
            }
        }
    }
}
