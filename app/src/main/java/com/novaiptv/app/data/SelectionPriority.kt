package com.novaiptv.app.data

import com.novaiptv.app.player.PlayerBackend

/** جهت جابه‌جایی دستی موارد انتخاب‌شده. */
enum class PriorityMoveDirection {
    UP,
    DOWN,
    TOP,
    BOTTOM
}

/**
 * قوانین رسمی اولویت انتخاب و جابه‌جایی در Nova IPTV:
 * ۱. ترتیب تیک‌زدن کاربر (اولین تیک = بالاترین اولویت)
 * ۲. ترتیب دستی کاربر
 * ۳. ترتیب پیش‌فرض Playlist فقط برای موارد بدون ترتیب شخصی
 */
object SelectionPriority {

    /**
     * اضافه‌کردن یا حذف یک مورد از لیست انتخاب مرتب‌شده.
     * افزودن مورد جدید هرگز اولویت موارد قبلی را تغییر نمی‌دهد.
     */
    fun toggleOrdered(current: List<String>, key: String): List<String> =
        if (key in current) current.filterNot { it == key } else current + key

    /**
     * انتخاب همه موارد: مواردی که قبلاً تیک خورده بودند با همان اولویت اولیه در ابتدا می‌مانند
     * و بقیه موارد به ترتیب نمایش فعلی اضافه می‌شوند.
     */
    fun selectAllPreservingOrder(current: List<String>, allKeys: List<String>): List<String> {
        val result = LinkedHashSet<String>()
        val validSet = allKeys.toHashSet()
        for (key in current) {
            if (key in validSet) result.add(key)
        }
        for (key in allKeys) {
            result.add(key)
        }
        return result.toList()
    }

    /**
     * بسط انتخاب‌های دسته و کانال بدون هیچ مورد تکراری.
     * اگر کاربر وارد دسته مشخصی شده و کانال‌های آن را تیک زده باشد، همان انتخاب‌های کانال ملاک است.
     */
    fun expandSelectedChannels(
        selectedOrderedUrls: List<String>,
        selectedOrderedGroups: List<String>,
        allChannels: List<Channel>,
        focusedGroup: String? = null
    ): List<Channel> {
        val byUrl = LinkedHashMap<String, Channel>()
        for (ch in allChannels) {
            if (ch.url !in byUrl) byUrl[ch.url] = ch
        }

        val ordered = LinkedHashMap<String, Channel>()
        if (focusedGroup != null && selectedOrderedUrls.isNotEmpty()) {
            for (url in selectedOrderedUrls) {
                val ch = byUrl[url]
                if (ch != null && ch.group == focusedGroup) ordered[url] = ch
            }
            return ordered.values.toList()
        }

        // اول دسته‌های تیک‌خورده به ترتیب زمان تیک‌زدن
        for (group in selectedOrderedGroups) {
            for (ch in allChannels) {
                if (ch.group == group && ch.url !in ordered) {
                    ordered[ch.url] = ch
                }
            }
        }
        // سپس کانال‌های تیک‌خورده به ترتیب زمان تیک‌زدن (بدون تکرار)
        for (url in selectedOrderedUrls) {
            if (url !in ordered) {
                val ch = byUrl[url]
                if (ch != null) ordered[url] = ch
            }
        }
        return ordered.values.toList()
    }

    /**
     * جابه‌جایی دستی یک یا چند مورد با حفظ دقیق ترتیب زمان تیک‌زدن.
     * هیچ موردی حذف یا تکراری نمی‌شود.
     */
    fun reorderBySelectionOrder(
        allKeys: List<String>,
        selectedOrderedKeys: List<String>,
        direction: PriorityMoveDirection
    ): List<String> {
        if (allKeys.size < 2 || selectedOrderedKeys.isEmpty()) return allKeys
        val validAll = allKeys.toHashSet()
        val pickedOrdered = LinkedHashSet<String>()
        for (key in selectedOrderedKeys) {
            if (key in validAll) pickedOrdered.add(key)
        }
        if (pickedOrdered.isEmpty()) return allKeys

        val pickedList = pickedOrdered.toList()
        val remaining = allKeys.filterNot { it in pickedOrdered }

        return when (direction) {
            PriorityMoveDirection.TOP -> pickedList + remaining
            PriorityMoveDirection.BOTTOM -> remaining + pickedList
            PriorityMoveDirection.UP -> {
                if (pickedList.size == 1) {
                    val idx = allKeys.indexOf(pickedList[0])
                    if (idx <= 0) allKeys else {
                        val copy = allKeys.toMutableList()
                        copy[idx] = copy[idx - 1]
                        copy[idx - 1] = pickedList[0]
                        copy
                    }
                } else {
                    val firstIdx = allKeys.indexOfFirst { it in pickedOrdered }
                    val insertPos = (firstIdx - 1).coerceIn(0, remaining.size)
                    buildList(allKeys.size) {
                        addAll(remaining.subList(0, insertPos))
                        addAll(pickedList)
                        addAll(remaining.subList(insertPos, remaining.size))
                    }
                }
            }
            PriorityMoveDirection.DOWN -> {
                if (pickedList.size == 1) {
                    val idx = allKeys.indexOf(pickedList[0])
                    if (idx < 0 || idx >= allKeys.lastIndex) allKeys else {
                        val copy = allKeys.toMutableList()
                        copy[idx] = copy[idx + 1]
                        copy[idx + 1] = pickedList[0]
                        copy
                    }
                } else {
                    val firstIdx = allKeys.indexOfFirst { it in pickedOrdered }
                    val insertPos = (firstIdx + 1).coerceIn(0, remaining.size)
                    buildList(allKeys.size) {
                        addAll(remaining.subList(0, insertPos))
                        addAll(pickedList)
                        addAll(remaining.subList(insertPos, remaining.size))
                    }
                }
            }
        }
    }

    /**
     * ادغام موارد منتقل‌شده در دسته مقصد به ترتیب زمان انتخاب.
     * در حالت پیش‌فرض (placeAtTop = true) اولین مورد انتخاب‌شده بالاتر از بقیه در ابتدای مقصد می‌نشیند
     * و ترتیب دستی قبلی سایر موارد موجود بدون تغییر در ادامه حفظ می‌شود.
     */
    fun mergeIntoDestination(
        existingTargetUrls: List<String>,
        movedUrlsInSelectionOrder: List<String>,
        placeAtTop: Boolean = true
    ): List<String> {
        val movedUnique = LinkedHashSet<String>()
        movedUrlsInSelectionOrder.forEach { movedUnique.add(it) }
        val remaining = existingTargetUrls.filterNot { it in movedUnique }
        return if (placeAtTop) movedUnique.toList() + remaining else remaining + movedUnique.toList()
    }

    /**
     * اولویت واقعی موتور پخش:
     * ۱. موتور اختصاصی کانال (engineByUrl)
     * ۲. موتور اختصاصی دسته (engineByGroup)
     * ۳. موتور پیش‌فرض برنامه (appDefault)
     */
    fun resolveEffectiveEngine(
        url: String,
        group: String,
        edits: PlaylistEdits,
        appDefault: PlayerBackend
    ): PlayerBackend {
        val channelName = edits.engineByUrl[url]
        val groupName = edits.engineByGroup[group]
        val picked = channelName ?: groupName
        return PlayerBackend.entries.firstOrNull { it.name == picked } ?: appDefault
    }

    /** تعداد کانال‌های دارای موتور اختصاصی داخل دسته‌های انتخاب‌شده. */
    fun countChannelEngineOverrides(
        groups: Collection<String>,
        allChannels: List<Channel>,
        edits: PlaylistEdits
    ): Int {
        if (groups.isEmpty() || edits.engineByUrl.isEmpty()) return 0
        val groupSet = groups.toHashSet()
        return allChannels
            .asSequence()
            .filter { it.url !in edits.deletedUrls && edits.effectiveGroup(it) in groupSet }
            .map { it.url }
            .distinct()
            .count { it in edits.engineByUrl }
    }

    /**
     * تغییر موتور یک یا چند دسته.
     * اگر [overwriteChannelOverrides] false باشد، تنظیمات اختصاصی کانال‌ها کاملاً دست‌نخورده می‌مانند.
     */
    fun applyCategoryEngine(
        edits: PlaylistEdits,
        groups: Collection<String>,
        allChannels: List<Channel>,
        picked: PlayerBackend?,
        overwriteChannelOverrides: Boolean
    ): PlaylistEdits {
        val groupSet = groups.toHashSet()
        val groupMap = edits.engineByGroup.toMutableMap()
        for (group in groupSet) {
            if (picked == null) groupMap.remove(group) else groupMap[group] = picked.name
        }

        val urlMap = edits.engineByUrl.toMutableMap()
        if (overwriteChannelOverrides) {
            for (ch in allChannels) {
                if (ch.url in edits.deletedUrls) continue
                if (edits.effectiveGroup(ch) in groupSet) {
                    if (picked == null) urlMap.remove(ch.url) else urlMap[ch.url] = picked.name
                }
            }
        }
        return edits.copy(engineByGroup = groupMap, engineByUrl = urlMap)
    }
}
