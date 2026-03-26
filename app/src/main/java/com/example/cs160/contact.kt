package com.example.cs160

import android.net.Uri

data class contact(
    var name: String,
    var phone: String,
    var profileImageUri: Uri? = null
)