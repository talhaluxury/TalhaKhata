package com.talhaluxury.talhakhata.khata.ui

/** Screens of the Khata (accounts) section. "-" in a route means "nothing chosen". */
object KhataRoutes {
    const val HOME = "khata"

    const val SUPPLIERS = "khata/suppliers"
    const val SUPPLIER = "khata/supplier/{id}"
    fun supplier(id: String) = "khata/supplier/$id"

    const val CUSTOMERS = "khata/customers"
    const val CUSTOMER = "khata/customer/{id}"
    fun customer(id: String) = "khata/customer/$id"

    const val PURCHASES = "khata/purchases"
    const val PURCHASE_NEW = "khata/purchase/new/{party}"
    const val PURCHASE_EDIT = "khata/purchase/edit/{id}"
    const val PURCHASE = "khata/purchase/{id}"
    fun purchaseNew(supplierId: String? = null) = "khata/purchase/new/${supplierId ?: "-"}"
    fun purchaseEdit(id: String) = "khata/purchase/edit/$id"
    fun purchase(id: String) = "khata/purchase/$id"

    const val SALES = "khata/sales"
    const val SALE_NEW = "khata/sale/new/{party}"
    const val SALE_EDIT = "khata/sale/edit/{id}"
    const val SALE = "khata/sale/{id}"
    fun saleNew(customerId: String? = null) = "khata/sale/new/${customerId ?: "-"}"
    fun saleEdit(id: String) = "khata/sale/edit/$id"
    fun sale(id: String) = "khata/sale/$id"

    const val SUPPLIER_PAYMENTS = "khata/spayments"
    const val SPAY_NEW = "khata/spay/new/{party}"
    const val SPAY_EDIT = "khata/spay/edit/{id}"
    fun spayNew(supplierId: String? = null) = "khata/spay/new/${supplierId ?: "-"}"
    fun spayEdit(id: String) = "khata/spay/edit/$id"

    const val CUSTOMER_PAYMENTS = "khata/cpayments"
    const val CPAY_NEW = "khata/cpay/new/{party}"
    const val CPAY_EDIT = "khata/cpay/edit/{id}"
    fun cpayNew(customerId: String? = null) = "khata/cpay/new/${customerId ?: "-"}"
    fun cpayEdit(id: String) = "khata/cpay/edit/$id"

    const val STOCK = "khata/stock"
    const val CASHBOOK = "khata/cashbook"
    const val REPORTS = "khata/reports"
    const val SEARCH = "khata/search"
}
