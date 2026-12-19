package dev.gaurav.tasks

import dev.gaurav.tasks.R.drawable as I

// A suggestion is local, visible and changeable. Store a stable key, never a resource id.
enum class ProjectSymbol(
    val id: String,
    val label: String,
    val icon: Int,
    vararg val keywords: String,
) {
    FOLDER("folder", "Folder", I.ic_folder),
    HOUSE("house", "House", I.ic_house, "home", "house", "flat", "garden"),
    LAPTOP("laptop", "Laptop", I.ic_laptop, "website", "code", "tech", "dev"),
    WORK("work", "Briefcase", I.ic_briefcase_business, "work", "office", "job"),
    BOOK("book", "Book", I.ic_book_open, "books", "learning", "study", "reading", "school"),
    HEART("heart", "Health", I.ic_heart_pulse, "health", "fitness", "gym", "exercise"),
    PEN("pen", "Pencil", I.ic_pencil, "studio", "writing", "art", "design"),
    TRAVEL("travel", "Train", I.ic_train_front, "travel", "holiday", "trip"),
    MUSIC("music", "Music", I.ic_music, "music", "piano", "guitar"),
    SHOPPING("shopping", "Shopping", I.ic_shopping_basket, "shopping", "groceries"),
    COFFEE("coffee", "Coffee", I.ic_coffee, "coffee", "friends", "food"),
    LEAF("leaf", "Sprout", I.ic_sprout, "plants", "outdoors"),
    SNOW("snow", "Snowflake", I.ic_snowflake, "christmas", "winter"),
    STAR("star", "Star", I.ic_star, "personal", "goals");

    companion object {
        fun forProject(project: Project): ProjectSymbol {
            entries
                .firstOrNull { it.id == project.symbol }
                ?.let {
                    return it
                }
            val words = project.name.lowercase().split(' ', '-', '_')
            return entries.firstOrNull { symbol -> symbol.keywords.any { it in words } } ?: FOLDER
        }
    }
}
