package et.lifeshare

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.ContextMenu
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.AbsListView
import android.widget.EditText
import android.widget.ImageView
import android.widget.ArrayAdapter
import android.widget.PopupMenu
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.view.ActionMode
import androidx.core.os.LocaleListCompat
import com.google.android.material.textfield.TextInputLayout
import et.lifeshare.databinding.ActivityMainBinding
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private var photoUri: Uri? = null
    private var dateMillis = 0L
    private var actionMode: ActionMode? = null

    // Modern way: contract-based, registered up front, result delivered to a lambda.
    private val pickModern =
        registerForActivityResult(ActivityResultContracts.GetContent()) { setPhoto(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.spBlood.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            resources.getStringArray(R.array.blood_types)
        )

        b.lvCenters.choiceMode = AbsListView.CHOICE_MODE_MULTIPLE
        b.lvCenters.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_multiple_choice,
            resources.getStringArray(R.array.center_names)
        )
        // Let the ListView scroll inside the ScrollView.
        b.lvCenters.setOnTouchListener { v, _ ->
            v.parent.requestDisallowInterceptTouchEvent(true); false
        }
        b.lvCenters.setOnItemLongClickListener { _, _, _, _ ->
            if (actionMode == null) actionMode = startSupportActionMode(cab)
            updateCabTitle(); true
        }
        b.lvCenters.setOnItemClickListener { _, _, _, _ -> updateCabTitle() }

        clearErrorOnType(b.etName, b.layoutName)
        b.etPhone.filters = arrayOf(phoneFilter)
        clearErrorOnType(b.etPhone, b.layoutPhone) { b.layoutPhone.helperText = phoneHelper(it) }
        b.layoutPhone.helperText = phoneHelper("")

        b.btnDate.setOnClickListener { showDatePicker() }
        b.btnPickLegacy.setOnClickListener {
            @Suppress("DEPRECATION")
            startActivityForResult(
                Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI), REQ_PICK
            )
        }
        b.btnPickModern.setOnClickListener { pickModern.launch("image/*") }

        registerForContextMenu(b.imgPhoto) // floating context menu on long-press
        b.btnMore.setOnClickListener { showPopup(it) }
        b.btnSubmit.setOnClickListener { submit() }

        if (savedInstanceState != null) {
            photoUri = savedInstanceState.getString(KEY_PHOTO)?.let(Uri::parse)
            dateMillis = savedInstanceState.getLong(KEY_DATE)
        }
        photoUri?.let { b.imgPhoto.setImageURI(it) }
        showDate()
    }

    // Views with ids (text, radios, checks, spinner, list) restore themselves; the rest is saved here.
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PHOTO, photoUri?.toString())
        outState.putLong(KEY_DATE, dateMillis)
    }

    @Deprecated("Legacy API, kept to demonstrate startActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK && resultCode == RESULT_OK) setPhoto(data?.data)
    }

    private fun setPhoto(uri: Uri?) {
        photoUri = uri
        if (uri != null) {
            b.imgPhoto.setPadding(0, 0, 0, 0)
            b.imgPhoto.scaleType = ImageView.ScaleType.CENTER_CROP
            b.imgPhoto.setImageURI(uri)
        } else {
            val pad = (60 * resources.displayMetrics.density).toInt()
            b.imgPhoto.setPadding(pad, pad, pad, pad)
            b.imgPhoto.scaleType = ImageView.ScaleType.FIT_CENTER
            b.imgPhoto.setImageResource(android.R.drawable.ic_menu_gallery)
        }
    }

    private fun clearErrorOnType(et: EditText, layout: TextInputLayout, extra: (String) -> Unit = {}) {
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { layout.error = null }
            override fun afterTextChanged(s: Editable?) { extra(s.toString()) }
        })
    }

    // Blocks any keystroke/paste that would not be a prefix of a valid Ethiopian mobile number,
    // so it also caps the length (10 digits for 09/07, 13 chars for +251, 12 for 251).
    private val phoneFilter = InputFilter { source, start, end, dest, dstart, dend ->
        if (start == end) return@InputFilter null // deletion
        val clean = source.subSequence(start, end).filter { it.isDigit() || it == '+' }.toString()
        val result = dest.substring(0, dstart) + clean + dest.substring(dend)
        when {
            !PHONE_PREFIX.matches(result) -> ""
            clean.length != end - start -> clean
            else -> null
        }
    }

    private fun phoneHelper(raw: String): String {
        val local = when {
            raw.startsWith("+251") -> raw.drop(4)
            raw.startsWith("251") -> raw.drop(3)
            raw.startsWith("0") -> raw.drop(1)
            else -> ""
        }
        if (local.isEmpty()) return getString(R.string.phone_hint_start)
        val carrier = getString(if (local[0] == '9') R.string.carrier_ethio else R.string.carrier_safaricom)
        return if (local.length == 9) getString(R.string.phone_ok, carrier)
        else getString(R.string.phone_progress, carrier, local.length)
    }

    private fun showDatePicker() {
        val c = Calendar.getInstance().apply { if (dateMillis != 0L) timeInMillis = dateMillis }
        DatePickerDialog(this, { _, y, m, d ->
            dateMillis = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }.timeInMillis
            showDate()
        }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH]).apply {
            datePicker.minDate = System.currentTimeMillis() - 1000
        }.show()
    }

    private fun showDate() {
        b.btnDate.text =
            if (dateMillis == 0L) getString(R.string.pick_date) else formatDate(dateMillis)
    }

    private fun formatDate(ms: Long) = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

    private fun checkedCenters(): List<String> {
        val names = resources.getStringArray(R.array.center_names)
        return names.filterIndexed { i, _ -> b.lvCenters.isItemChecked(i) }
    }

    private fun submit() {
        val name = b.etName.text.toString().trim()
        if (name.isEmpty()) { b.layoutName.error = getString(R.string.err_name); return }
        b.layoutName.error = null
        val phone = b.etPhone.text.toString().replace(Regex("[\\s-]"), "")
        if (!ET_PHONE.matches(phone)) { b.layoutPhone.error = getString(R.string.err_phone); return }
        b.layoutPhone.error = null
        if (dateMillis == 0L) { b.btnDate.error = getString(R.string.err_date); return }
        b.btnDate.error = null

        val health = listOfNotNull(
            if (b.cbWeight.isChecked) getString(R.string.health_weight) else null,
            if (b.cbHealthy.isChecked) getString(R.string.health_good) else null,
        )
        val intent = Intent(this, ResultActivity::class.java)
            .putExtra("name", name)
            .putExtra("phone", phone)
            .putExtra("gender", getString(if (b.rbMale.isChecked) R.string.male else R.string.female))
            .putExtra("blood", b.spBlood.selectedItem.toString())
            .putExtra("date", formatDate(dateMillis))
            .putStringArrayListExtra("health", ArrayList(health))
            .putExtra("emergency", b.swEmergency.isChecked)
            .putStringArrayListExtra("centers", ArrayList(checkedCenters()))
        photoUri?.let {
            intent.setData(it).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(intent)
    }

    private fun resetForm() {
        b.etName.text?.clear(); b.etPhone.text?.clear()
        b.rbMale.isChecked = true; b.spBlood.setSelection(0)
        b.cbWeight.isChecked = false; b.cbHealthy.isChecked = false; b.swEmergency.isChecked = false
        b.lvCenters.clearChoices(); b.lvCenters.requestLayout()
        dateMillis = 0L; showDate(); setPhoto(null)
    }

    private fun setLanguage(tag: String) =
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))

    // ---- Options menu ----
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu); return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_english -> { setLanguage("en"); true }
        R.id.action_amharic -> { setLanguage("am"); true }
        R.id.action_reset -> { resetForm(); true }
        else -> super.onOptionsItemSelected(item)
    }

    // ---- Floating context menu (photo) ----
    override fun onCreateContextMenu(menu: ContextMenu, v: View, info: ContextMenu.ContextMenuInfo?) {
        super.onCreateContextMenu(menu, v, info)
        menuInflater.inflate(R.menu.photo_context, menu)
    }

    override fun onContextItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.ctx_choose -> { pickModern.launch("image/*"); true }
        R.id.ctx_remove -> { setPhoto(null); true }
        else -> super.onContextItemSelected(item)
    }

    // ---- Popup menu ----
    private fun showPopup(anchor: View) {
        PopupMenu(this, anchor).apply {
            menuInflater.inflate(R.menu.more_popup, menu)
            setOnMenuItemClickListener {
                val text = if (it.itemId == R.id.pop_compat) R.string.compat_text else R.string.tips_text
                AlertDialog.Builder(this@MainActivity).setTitle(it.title).setMessage(text)
                    .setPositiveButton(R.string.ok, null).show()
                true
            }
        }.show()
    }

    // ---- Contextual Action Bar (bonus) ----
    private val cab = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            mode.menuInflater.inflate(R.menu.cab_menu, menu); return true
        }
        override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = false
        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            val all = item.itemId == R.id.cab_all
            for (i in 0 until b.lvCenters.count) b.lvCenters.setItemChecked(i, all)
            updateCabTitle(); return true
        }
        override fun onDestroyActionMode(mode: ActionMode) { actionMode = null }
    }

    private fun updateCabTitle() {
        actionMode?.title = getString(R.string.cab_title, b.lvCenters.checkedItemCount)
    }

    companion object {
        // 09xxxxxxxx / 07xxxxxxxx, also as +251… or 251…
        private val ET_PHONE = Regex("^(\\+251|251|0)[79]\\d{8}$")
        // every valid prefix of 09/07xxxxxxxx, +2519/7…, 2519/7…
        private val PHONE_PREFIX = Regex(
            "^(?:|\\+|\\+2|\\+25|\\+251(?:[79]\\d{0,8})?|2|25|251(?:[79]\\d{0,8})?|0(?:[79]\\d{0,8})?)$"
        )
        private const val REQ_PICK = 1
        private const val KEY_PHOTO = "photo"
        private const val KEY_DATE = "date"
    }
}
