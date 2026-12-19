package com.example.domain.validation

import com.example.domain.model.Product
import com.example.domain.model.ProductCategory

object FormValidators {
    private val EMAIL_REGEX =
        Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateFullName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Full name is required."
            trimmed.length < 2 -> "Name must be at least 2 characters."
            trimmed.length > 100 -> "Name cannot exceed 100 characters."
            else -> null
        }
    }

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email address is required."
            !EMAIL_REGEX.matches(trimmed) -> "Enter a valid email address."
            else -> null
        }
    }

    fun validatePassword(password: String): String? {
        return when {
            password.isEmpty() -> "Password is required."
            password.length < 8 -> "Password must be at least 8 characters."
            !password.any { it.isDigit() } || !password.any { it.isLetter() } ->
                "Password must contain at least one letter and one number."
            else -> null
        }
    }

    fun validatePhone(phone: String, required: Boolean = true): String? {
        val digits = phone.filter { it.isDigit() }
        if (!required && phone.isBlank()) return null
        return when {
            digits.isEmpty() -> "Mobile number is required."
            digits.length < 10 || digits.length > 15 ->
                "Enter a valid 10 to 15 digit mobile number."
            else -> null
        }
    }

    fun validateAddress(
        addressLine: String,
        city: String,
        pincode: String
    ): String? {
        val cleanLine = addressLine.trim()
        val cleanCity = city.trim()
        val cleanPin = pincode.trim()
        return when {
            cleanLine.length < 4 -> "Street/flat address must be at least 4 characters."
            cleanLine.length > 300 -> "Street/flat address cannot exceed 300 characters."
            cleanCity.length < 2 -> "Enter a valid city name."
            cleanCity.length > 80 -> "City name cannot exceed 80 characters."
            cleanPin.length < 3 -> "Enter a valid postal/pincode."
            cleanPin.length > 16 -> "Postal/pincode cannot exceed 16 characters."
            else -> null
        }
    }

    fun validateDeliveryAddress(addressText: String): String? {
        val clean = addressText.trim()
        return when {
            clean.length < 4 -> "Please enter or pin your delivery address (min 4 characters)."
            clean.length > 400 -> "Delivery address cannot exceed 400 characters."
            else -> null
        }
    }

    private val GST_REGEX = Regex("^[A-Za-z0-9\\-]{5,32}$")

    fun validateDealerRegistration(
        businessName: String,
        ownerName: String,
        phone: String,
        gstNumber: String,
        city: String,
        address: String
    ): String? {
        val cleanBusiness = businessName.trim()
        val cleanPhone = phone.trim()
        val cleanGst = gstNumber.trim()
        val cleanCity = city.trim()
        val cleanAddress = address.trim()
        val ownerErr = validateFullName(ownerName)
        val phoneErr = validatePhone(cleanPhone, required = true)
        return when {
            cleanBusiness.length < 2 -> "Enter a valid business/firm name (min 2 characters)."
            cleanBusiness.length > 140 -> "Business/firm name cannot exceed 140 characters."
            ownerErr != null -> ownerErr
            phoneErr != null -> phoneErr
            cleanPhone.length > 24 -> "Mobile number cannot exceed 24 characters."
            cleanGst.length < 5 -> "Enter a valid GSTIN / Business Tax ID (min 5 characters)."
            cleanGst.length > 32 -> "GSTIN / Business Tax ID cannot exceed 32 characters."
            !GST_REGEX.matches(cleanGst) -> "GSTIN / Business Tax ID may only contain letters, numbers, and hyphens."
            cleanCity.length < 2 -> "Enter a valid city name."
            cleanCity.length > 80 -> "City name cannot exceed 80 characters."
            cleanAddress.length < 4 -> "Enter a complete warehouse or shop address."
            cleanAddress.length > 300 -> "Warehouse/shop address cannot exceed 300 characters."
            else -> null
        }
    }

    fun filterCatalogProducts(
        products: List<Product>,
        query: String,
        category: ProductCategory? = null
    ): List<Product> {
        val q = query.trim()
        return products.filter { prod ->
            val catOk = category == null || prod.category.equals(category.displayName, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                prod.name.contains(q, ignoreCase = true) ||
                prod.sku.contains(q, ignoreCase = true) ||
                prod.description.contains(q, ignoreCase = true) ||
                prod.stages.contains(q, ignoreCase = true) ||
                prod.category.contains(q, ignoreCase = true)
            catOk && queryOk
        }
    }
}
