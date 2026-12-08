package et.lifeshare

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import et.lifeshare.databinding.ActivityResultBinding

class ResultActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityResultBinding.inflate(layoutInflater)
        setContentView(b.root)
        title = getString(R.string.result_title)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val i = intent
        fun list(key: String) =
            i.getStringArrayListExtra(key).orEmpty().joinToString(", ").ifEmpty { getString(R.string.none) }

        b.tvName.text = getString(R.string.row_name, i.getStringExtra("name"))
        b.tvPhone.text = getString(R.string.row_phone, i.getStringExtra("phone").orEmpty().ifEmpty { getString(R.string.none) })
        b.tvGender.text = getString(R.string.row_gender, i.getStringExtra("gender"))
        b.tvBlood.text = getString(R.string.row_blood, i.getStringExtra("blood"))
        b.tvDate.text = getString(R.string.row_date, i.getStringExtra("date"))
        b.tvHealth.text = getString(R.string.row_health, list("health"))
        b.tvEmergency.text = getString(
            R.string.row_emergency,
            getString(if (i.getBooleanExtra("emergency", false)) R.string.yes else R.string.no)
        )
        b.tvCenters.text = getString(R.string.row_centers, list("centers"))
        b.btnShare.setOnClickListener {
            val text = listOf(b.tvName, b.tvPhone, b.tvGender, b.tvBlood, b.tvDate, b.tvHealth, b.tvEmergency, b.tvCenters)
                .joinToString("\n") { it.text }
            val send = Intent(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
                .putExtra(Intent.EXTRA_TEXT, getString(R.string.share_header) + "\n\n" + text)
            val photo = i.data
            if (photo != null) {
                send.setType("image/*").putExtra(Intent.EXTRA_STREAM, photo)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else send.setType("text/plain")
            startActivity(Intent.createChooser(send, getString(R.string.share)))
        }
        i.data?.let {
            b.imgResult.setPadding(0, 0, 0, 0)
            b.imgResult.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            b.imgResult.setImageURI(it)
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
