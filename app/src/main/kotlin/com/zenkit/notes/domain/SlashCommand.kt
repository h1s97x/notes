package com.zenkit.notes.domain

enum class SlashCommand(val targetType: BlockType) {
    HEADING1(BlockType.HEADING1),
    HEADING2(BlockType.HEADING2),
    HEADING3(BlockType.HEADING3),
    TODO(BlockType.TODO),
    IMAGE(BlockType.IMAGE),
    TABLE(BlockType.TABLE),
    DIVIDER(BlockType.DIVIDER),
    HIGHLIGHT(BlockType.HIGHLIGHT),
    CODE(BlockType.CODE),
    BULLET(BlockType.BULLET),
    NUMBERED(BlockType.NUMBERED),
    QUOTE(BlockType.QUOTE),
    PARAGRAPH(BlockType.PARAGRAPH),
    ;

    companion object {
        val all: List<SlashCommand> = listOf(
            HEADING1, HEADING2, HEADING3, TODO, BULLET, NUMBERED, HIGHLIGHT, QUOTE, CODE, DIVIDER, TABLE, IMAGE, PARAGRAPH,
        )

        val defaultRecent: List<SlashCommand> = listOf(HEADING1, HEADING2, TODO, IMAGE)

        fun fromName(raw: String): SlashCommand? = entries.firstOrNull { it.name == raw }
    }
}

object SlashCommands {
    const val MAX_RECENT = 4

    /** Returns the most-recently used commands (filled with defaults) plus the remaining commands. */
    fun menu(recentNames: List<String>): Pair<List<SlashCommand>, List<SlashCommand>> {
        val recent = recentNames.mapNotNull { SlashCommand.fromName(it) }.distinct().take(MAX_RECENT)
        val filled = (recent + SlashCommand.defaultRecent).distinct().take(MAX_RECENT)
        val rest = SlashCommand.all.filterNot { it in filled }
        return filled to rest
    }

    fun record(recentNames: List<String>, command: SlashCommand): List<String> {
        val cleaned = recentNames.mapNotNull { SlashCommand.fromName(it) }
        return (listOf(command.name) + cleaned.filterNot { it == command }.map { it.name }).distinct().take(MAX_RECENT)
    }
}
