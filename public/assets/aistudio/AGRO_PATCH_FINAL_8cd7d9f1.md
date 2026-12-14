# تعديلات أخيرة — ٣ ملفات

ارفع الملف ده في شات AI Studio واكتب تحته:
«طبّق التعديلات اللي في الملف ده بالظبط على الملفات المذكورة، وما تغيرش أي حاجة تانية.»

---

## ١) app/src/main/java/com/example/ui/invoices/InvoiceItemCard.kt

**أ) ضيف السطور دي جوه الدالة `InvoiceItemCard`، بعد تعريف `status` وقبل `Card(`:**

```kotlin
    val totalAmountColor = when {
        isCancelled -> Color(0xFF9CA3AF)
        status == "paid" -> Color(0xFF15803D)
        status == "partial" -> Color(0xFFB45309)
        else -> Color(0xFFB91C1C)
    }
```

**ب) في بلوك «الإجمالي» غيّر لون المبلغ من `AgroDarkGreen` لـ `totalAmountColor`:**

قبل:
```kotlin
                Column {
                    Text(text = "الإجمالي:", fontSize = 11.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(invoice.total)} $currencyLabel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AgroDarkGreen
                    )
                }
```

بعد:
```kotlin
                Column {
                    Text(text = "الإجمالي:", fontSize = 11.sp, color = Color.Gray)
                    Text(
                        text = "${AgroFormatter.formatMoney(invoice.total)} $currencyLabel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = totalAmountColor
                    )
                }
```

---

## ٢) app/src/main/java/com/example/data/model/Models.kt

في `enum class LedgerEntryType`:

قبل: `OPENING_BALANCE("رصيد افتتاحي"),`
بعد: `OPENING_BALANCE("مديونية سابقة"),`

---

## ٣) app/src/main/java/com/example/data/util/AgroBusinessLogic.kt

جوه بلوك إنشاء قيد الرصيد الافتتاحي:

قبل:
```kotlin
                        type = LedgerEntryType.OPENING_BALANCE,
                        title = "رصيد افتتاحي",
```
بعد:
```kotlin
                        type = LedgerEntryType.OPENING_BALANCE,
                        title = "مديونية سابقة",
```

---

## مهم
- ما تلمسش «رصيد افتتاحي» بتاع المخزون (في AgroRepository.kt: `party = "رصيد افتتاحي"` و `"رصيد افتتاحي عند إضافة الحجم"` و `"رصيد افتتاحي للصنف"`). دي حاجة تانية خالص.
- ملف AgroExportAndPrintHelper.kt مش محتاج أي تعديل، هو محدّث بالفعل.
