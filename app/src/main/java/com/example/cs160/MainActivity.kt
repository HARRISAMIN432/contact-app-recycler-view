package com.example.cs160

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity(), ContactAdapter.OnContactActionListener {

    // ── UI references ──────────────────────────────────────────────────────────
    private lateinit var etName: EditText
    private lateinit var etPhone: EditText
    private lateinit var btnSave: Button
    private lateinit var btnLoadContacts: Button
    private lateinit var recyclerViewContacts: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var btnSortToggle: ImageButton
    private lateinit var tvEmptyState: TextView

    // Add-form avatar views
    private lateinit var ivAddProfilePreview: ImageView
    private lateinit var ivAddPlaceholder: ImageView
    private lateinit var btnPickImage: Button

    // ── State ──────────────────────────────────────────────────────────────────
    private var selectedAddImageUri: Uri? = null
    private lateinit var contactAdapter: ContactAdapter
    private val contactList = mutableListOf<contact>()
    private var isAscending = true
    private var currentSearchQuery = ""

    // ── Image pickers ──────────────────────────────────────────────────────────
    private val addImagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri ?: return@registerForActivityResult
            selectedAddImageUri = uri
            ivAddProfilePreview.setImageURI(uri)
            ivAddProfilePreview.visibility = View.VISIBLE   // show real image
            ivAddPlaceholder.visibility    = View.GONE      // hide placeholder
        }

    private var editImagePickerCallback: ((Uri) -> Unit)? = null
    private val editImagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let { editImagePickerCallback?.invoke(it) }
        }

    private val requestContactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) loadContactsFromPhone()
            else Toast.makeText(this, "Contacts permission denied", Toast.LENGTH_SHORT).show()
        }

    // ── Lifecycle ──────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Bind views
        etName                = findViewById(R.id.etName)
        etPhone               = findViewById(R.id.etPhone)
        btnSave               = findViewById(R.id.btnSave)
        btnLoadContacts       = findViewById(R.id.btnLoadContacts)
        recyclerViewContacts  = findViewById(R.id.recyclerViewContacts)
        etSearch              = findViewById(R.id.etSearch)
        btnSortToggle         = findViewById(R.id.btnSortToggle)
        tvEmptyState          = findViewById(R.id.tvEmptyState)
        ivAddProfilePreview   = findViewById(R.id.ivAddProfilePreview)
        ivAddPlaceholder      = findViewById(R.id.ivAddPlaceholder)
        btnPickImage          = findViewById(R.id.btnPickImage)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }

        // RecyclerView
        contactAdapter = ContactAdapter(contactList, this)
        recyclerViewContacts.layoutManager = LinearLayoutManager(this)
        recyclerViewContacts.adapter       = contactAdapter

        // Buttons
        btnSave.setOnClickListener         { saveContact() }
        btnLoadContacts.setOnClickListener { checkPermissionAndLoadContacts() }

        // Tapping the avatar circle OR the button both open picker
        val launchAddPicker = View.OnClickListener { addImagePicker.launch("image/*") }
        btnPickImage.setOnClickListener(launchAddPicker)
        ivAddProfilePreview.setOnClickListener(launchAddPicker)
        ivAddPlaceholder.setOnClickListener(launchAddPicker)

        // Live search
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                currentSearchQuery = s?.toString() ?: ""
                contactAdapter.applyFilter(currentSearchQuery)
                updateEmptyState()
            }
        })

        // Sort toggle A→Z / Z→A
        btnSortToggle.setOnClickListener {
            isAscending = !isAscending
            btnSortToggle.setImageResource(
                if (isAscending) R.drawable.ic_sort_asc else R.drawable.ic_sort_desc
            )
            contactAdapter.sortList(isAscending, currentSearchQuery)
            updateEmptyState()
            Toast.makeText(this,
                if (isAscending) "Sorted A → Z" else "Sorted Z → A",
                Toast.LENGTH_SHORT).show()
        }

        updateEmptyState()
    }

    // ── Save contact ───────────────────────────────────────────────────────────
    private fun saveContact() {
        val name  = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        if (!validateInputs(name, phone, etName, etPhone)) return

        contactList.add(contact(name, phone, selectedAddImageUri))
        contactAdapter.sortList(isAscending, currentSearchQuery)
        updateEmptyState()

        Toast.makeText(this, "Contact saved!", Toast.LENGTH_SHORT).show()

        // Reset form
        etName.text.clear()
        etPhone.text.clear()
        selectedAddImageUri = null
        ivAddProfilePreview.setImageDrawable(null)
        ivAddProfilePreview.visibility = View.GONE
        ivAddPlaceholder.visibility    = View.VISIBLE
        etName.requestFocus()
    }

    private fun validateInputs(name: String, phone: String,
                               nameInput: EditText, phoneInput: EditText): Boolean {
        var valid = true
        if (name.isEmpty())  { nameInput.error  = "Name is required";         valid = false }
        if (phone.isEmpty()) { phoneInput.error = "Phone number is required"; valid = false }
        else if (phone.length < 10 || !phone.all { it.isDigit() || it == '+' }) {
            phoneInput.error = "Enter a valid phone number"; valid = false
        }
        return valid
    }

    // ── Adapter callbacks ──────────────────────────────────────────────────────
    override fun onItemClick(contact: contact) {
        Toast.makeText(this, "${contact.name}\n${contact.phone}", Toast.LENGTH_SHORT).show()
    }

    override fun onEditClick(contact: contact)   { showEditDialog(contact) }

    override fun onDeleteClick(contact: contact) {
        AlertDialog.Builder(this)
            .setTitle("Delete Contact")
            .setMessage("Delete ${contact.name}?")
            .setPositiveButton("Delete") { _, _ ->
                contactList.remove(contact)
                contactAdapter.refreshList(currentSearchQuery)
                updateEmptyState()
                Toast.makeText(this, "Contact deleted", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ── Edit dialog ────────────────────────────────────────────────────────────
    private fun showEditDialog(contact: contact) {
        val dv = LayoutInflater.from(this).inflate(R.layout.dialog_edit_contact, null)

        val etEditName      = dv.findViewById<EditText>(R.id.etEditName)
        val etEditPhone     = dv.findViewById<EditText>(R.id.etEditPhone)
        val ivEditPreview   = dv.findViewById<ImageView>(R.id.ivEditProfilePreview)
        val ivEditHolder    = dv.findViewById<ImageView>(R.id.ivEditPlaceholder)
        val btnEditPick     = dv.findViewById<Button>(R.id.btnEditPickImage)
        val btnRemove       = dv.findViewById<Button>(R.id.btnRemoveImage)

        etEditName.setText(contact.name)
        etEditPhone.setText(contact.phone)

        var tempUri: Uri? = contact.profileImageUri

        fun refreshEditAvatar() {
            if (tempUri != null) {
                ivEditPreview.setImageURI(tempUri)
                ivEditPreview.visibility = View.VISIBLE
                ivEditHolder.visibility  = View.GONE
                btnRemove.visibility     = View.VISIBLE
            } else {
                ivEditPreview.setImageDrawable(null)
                ivEditPreview.visibility = View.GONE
                ivEditHolder.visibility  = View.VISIBLE
                btnRemove.visibility     = View.GONE
            }
        }
        refreshEditAvatar()

        editImagePickerCallback = { uri ->
            tempUri = uri
            refreshEditAvatar()
        }

        val launchEditPicker = View.OnClickListener { editImagePicker.launch("image/*") }
        btnEditPick.setOnClickListener(launchEditPicker)
        ivEditPreview.setOnClickListener(launchEditPicker)
        ivEditHolder.setOnClickListener(launchEditPicker)

        btnRemove.setOnClickListener {
            tempUri = null
            refreshEditAvatar()
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Edit Contact")
            .setView(dv)
            .setPositiveButton("Update", null)
            .setNegativeButton("Cancel", null)
            .create()
        dialog.show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val n = etEditName.text.toString().trim()
            val p = etEditPhone.text.toString().trim()
            if (validateInputs(n, p, etEditName, etEditPhone)) {
                contact.name             = n
                contact.phone            = p
                contact.profileImageUri  = tempUri
                contactAdapter.sortList(isAscending, currentSearchQuery)
                updateEmptyState()
                Toast.makeText(this, "Contact updated", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }
    }

    // ── Load from phone ────────────────────────────────────────────────────────
    private fun checkPermissionAndLoadContacts() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
                    == PackageManager.PERMISSION_GRANTED -> loadContactsFromPhone()
            shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) ->
                AlertDialog.Builder(this)
                    .setTitle("Permission Required")
                    .setMessage("This app needs access to your contacts.")
                    .setPositiveButton("Grant") { _, _ ->
                        requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
                    }
                    .setNegativeButton("Deny", null).show()
            else -> requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun loadContactsFromPhone() {
        val loaded = mutableListOf<contact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection, null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->
            val ni = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pi = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val n = cursor.getString(ni) ?: ""; val p = cursor.getString(pi) ?: ""
                if (n.isNotBlank() && p.isNotBlank()) loaded.add(contact(n, p))
            }
        }
        if (loaded.isEmpty()) {
            Toast.makeText(this, "No contacts found", Toast.LENGTH_SHORT).show(); return
        }
        contactList.clear()
        contactList.addAll(loaded)
        contactAdapter.sortList(isAscending, currentSearchQuery)
        updateEmptyState()
        Toast.makeText(this, "${loaded.size} contacts loaded", Toast.LENGTH_SHORT).show()
    }

    // ── Empty state ────────────────────────────────────────────────────────────
    private fun updateEmptyState() {
        if (contactAdapter.itemCount == 0) {
            tvEmptyState.text = if (contactList.isEmpty())
                "No contacts yet.\nAdd one above!" else "No results for \"$currentSearchQuery\""
            tvEmptyState.visibility          = View.VISIBLE
            recyclerViewContacts.visibility  = View.GONE
        } else {
            tvEmptyState.visibility          = View.GONE
            recyclerViewContacts.visibility  = View.VISIBLE
        }
    }
}