package id.jws.masjid

import android.content.Context
import com.batoulapps.adhan.*
import com.batoulapps.adhan.data.DateComponents
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.io.File
import java.net.NetworkInterface
import java.util.*

class Server(private val ctx: Context, private val port: Int) : NanoHTTPD(port) {
    private val prefs = ctx.getSharedPreferences("jws", Context.MODE_PRIVATE)

    private fun settings(): JSONObject {
        val s = JSONObject("""{"pin":"1234","name":"Masjid Daarussalaam Ganjuran",
          "address":"Jl. Kinanti 99 Ganjuran Manukan Condongcatur Depok Sleman","city":"Sleman, Yogyakarta",
          "lat":-7.756,"lon":110.405,"bgType":"default","bgColor":"#063b2a","bgColor2":"#02120d","bgFit":"cover",
          "boxColor":"#0b5a3a","opacity":85,"agenda":"Ngajuk Qur'an 1448 H","agendaDate":"",
          "kajian":"Kajian Rutin Ba'da Maghrib\nBersama Ustadz H. Karim\nSelasa & Kamis malam",
          "hadits":"Sebaik-baik kalian adalah yang belajar Al-Qur'an dan mengajarkannya. (HR. Bukhari)",
          "running":"Mari makmurkan masjid dengan shalat berjamaah tepat waktu",
          "weather":"Cerah","temp":28,"hijri":0,
          "cImsak":0,"cSubuh":0,"cTerbit":0,"cDzuhur":0,"cAshar":0,"cMaghrib":0,"cIsya":0,
          "dMain":30,"dCount":10,"dAnalog":10,"dLive":20,"live":"",
          "adzan":3,"iqSubuh":10,"iqDzuhur":10,"iqAshar":10,"iqMaghrib":7,"iqIsya":10,"sholat":10,
          "off":"21:00","on":"03:00","test":0}""")
        val saved = JSONObject(prefs.getString("s", "{}")!!)
        saved.keys().forEach { s.put(it, saved.get(it)) }
        return s
    }

    // Parameter Kemenag: Subuh 20°, Isya 18°, ihtiyat 2 menit, Imsak = Subuh - 10
    private fun times(s: JSONObject, day: Int): JSONObject {
        val p = CalculationMethod.OTHER.parameters
        p.fajrAngle = 20.0; p.ishaAngle = 18.0; p.madhab = Madhab.SHAFI
        val d = Calendar.getInstance().apply { add(Calendar.DATE, day) }.time
        val t = PrayerTimes(Coordinates(s.getDouble("lat"), s.getDouble("lon")), DateComponents.from(d), p)
        fun ms(x: Date, ih: Int, key: String) = x.time + (ih + s.optInt(key)) * 60000L
        val fajr = ms(t.fajr, 2, "cSubuh")
        return JSONObject()
            .put("Imsak", fajr + (s.optInt("cImsak") - 10) * 60000L)
            .put("Subuh", fajr)
            .put("Terbit", ms(t.sunrise, -2, "cTerbit"))
            .put("Dzuhur", ms(t.dhuhr, 2, "cDzuhur"))
            .put("Ashar", ms(t.asr, 2, "cAshar"))
            .put("Maghrib", ms(t.maghrib, 2, "cMaghrib"))
            .put("Isya", ms(t.isha, 2, "cIsya"))
    }

    private fun ip() = NetworkInterface.getNetworkInterfaces().toList()
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }?.hostAddress ?: "?"

    private fun json(o: JSONObject, st: Response.Status = Response.Status.OK) =
        newFixedLengthResponse(st, "application/json; charset=utf-8", o.toString())

    private fun asset(n: String) =
        newChunkedResponse(Response.Status.OK, "text/html; charset=utf-8", ctx.assets.open(n))

    fun state(): JSONObject {
        val s = settings(); s.remove("pin")
        for (n in listOf("bg", "logo", "poster")) File(ctx.filesDir, n).let {
            if (it.exists()) s.put(n, "/img/$n?v=${it.lastModified()}")
        }
        return JSONObject().put("s", s).put("today", times(s, 0)).put("tomorrow", times(s, 1))
            .put("url", "http://${ip()}:$port/admin")
    }

    override fun serve(r: IHTTPSession): Response = try {
        val u = r.uri
        val authed = r.headers["x-pin"] == settings().getString("pin")
        when {
            u == "/" -> asset("display.html")
            u == "/admin" -> asset("bo.html")
            u == "/api/state" -> json(state())
            u.startsWith("/img/") -> {
                val f = File(ctx.filesDir, u.removePrefix("/img/"))
                if (f.name in listOf("bg", "logo", "poster") && f.exists())
                    newChunkedResponse(Response.Status.OK, "image/*", f.inputStream())
                else json(JSONObject(), Response.Status.NOT_FOUND)
            }
            !authed -> json(JSONObject().put("error", "PIN salah"), Response.Status.UNAUTHORIZED)
            u == "/api/settings" && r.method == Method.GET -> json(settings())
            u == "/api/settings" && r.method == Method.POST -> {
                val body = HashMap<String, String>(); r.parseBody(body)
                val s = settings(); val n = JSONObject(body["postData"]!!)
                n.keys().forEach { s.put(it, n.get(it)) }
                prefs.edit().putString("s", s.toString()).apply()
                json(JSONObject().put("ok", true))
            }
            u == "/api/upload" && r.method == Method.POST -> {
                val files = HashMap<String, String>(); r.parseBody(files)
                val name = r.parameters["name"]?.firstOrNull()
                require(name in listOf("bg", "logo", "poster"))
                File(files["f"]!!).copyTo(File(ctx.filesDir, name!!), true)
                json(JSONObject().put("ok", true))
            }
            else -> json(JSONObject(), Response.Status.NOT_FOUND)
        }
    } catch (e: Exception) {
        json(JSONObject().put("error", e.message), Response.Status.BAD_REQUEST)
    }
}
