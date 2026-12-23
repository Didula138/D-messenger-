package com.example.ui.components

import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassAccent
import com.example.ui.theme.liquidGlassPill
import com.example.ui.theme.liquidClickable
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class EmojiCategoryData(
    val name: String,
    val iconEmoji: String,
    val emojis: List<String>
)

val defaultEmojiCategories = listOf(
    EmojiCategoryData(
        name = "Smileys",
        iconEmoji = "😀",
        emojis = listOf(
            "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "🥲", "☺️", "😊", "😇", "🙂", "🙃", "😉", "😌", "😍", "🥰", "😘", "😗", "😙", "😚", "😋", "😛", "😝", "😜", "🤪", "🤨", "🧐", "🤓", "😎", "🥸", "🤩", "🥳", "😏", "😒", "😞", "😔", "😟", "😕", "🙁", "☹️", "😣", "😖", "😫", "😩", "🥺", "😢", "😭", "😤", "😠", "😡", "🤬", "🤯", "😳", "🥵", "🥶", "😱", "😨", "😰", "😥", "😓", "🤗", "🤔", "🤭", "🤫", "🤥", "😶", "😐", "😑", "😬", "🙄", "😯", "😦", "😧", "😮", "😲", "🥱", "😴", "🤤", "😪", "😵", "🤐", "🥴", "🤢", "🤮", "🤧", "😷", "🤒", "🤕"
        )
    ),
    EmojiCategoryData(
        name = "Hearts & Reactions",
        iconEmoji = "❤️",
        emojis = listOf(
            "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "💌", "💋", "💯", "🔥", "✨", "🌟", "💫", "💥", "💢", "💦", "💧", "💤", "💬", "💭"
        )
    ),
    EmojiCategoryData(
        name = "Gestures",
        iconEmoji = "👍",
        emojis = listOf(
            "👍", "👎", "👌", "🤌", "🤏", "✌️", "🤞", "🤟", "🤘", "🤙", "👈", "👉", "👆", "🖕", "👇", "☝️", "🖐️", "✋", "🤚", "🖐", "🖖", "👋", "💪", "🦾", "✍️", "🙏", "🤝", "👏", "🙌", "👐", "🤲"
        )
    ),
    EmojiCategoryData(
        name = "Animals & Nature",
        iconEmoji = "🐱",
        emojis = listOf(
            "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯", "🦁", "🐮", "🐷", "🐸", "🐵", "🙈", "🙉", "🙊", "🐒", "🐔", "🐧", "🐦", "🐤", "🐣", "🐥", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝", "🐛", "🦋", "🐌", "🐞", "🐜", "🦟", "🦗", "🕷️", "🦂", "🐢", "🐍", "🦎", "🐙", "🦑", "🦐", "🦞", "🦀", "🐡", "🐠", "🐟", "🐬", "🐳", "🐋", "🦈", "🦭", "🐊", "🐅", "🐆", "🐘", "🦛", "🦏", "🐪", "🐫", "🦒", "🦘", "🦬", "🐃", "🐂", "🐄", "🐎", "🐖", "🐏", "🐑", "🦙", "🐐", "🦌", "🐕", "🐩", "🐈", "🐓", "🦃", "🦚", "🦜", "🦩", "🕊️", "🐇", "🦝", "🦨", "🦡", "🦦", "🦥", "🦔"
        )
    ),
    EmojiCategoryData(
        name = "Food & Drink",
        iconEmoji = "🍕",
        emojis = listOf(
            "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍈", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌶️", "🫑", "🌽", "🥕", "🫒", "🧄", "🧅", "🥔", "🍠", "🥐", "🥯", "🍞", "🥖", "🥨", "🧀", "🥚", "🍳", "🧈", "🥞", "🧇", "🥓", "🥩", "🍗", "🍖", "🌭", "🍔", "🍟", "🍕", "🫓", "🥪", "🥙", "🧆", "🌮", "🌯", "🫔", "🥗", "🥘", "🫕", "🥫", "🍝", "🍜", "🍲", "🍛", "🍣", "🍱", "🥟", "🦪", "🍤", "🍙", "🍚", "🍘", "🍥", "🥠", "🥮", "🍢", "🍡", "🍧", "🍨", "🍦", "🥧", "🧁", "🍰", "🎂", "🍮", "🍭", "🍬", "🍫", "🍿", "🍩", "🍪", "🌰", "🥜", "🍯", "🥛", "☕", "🫖", "🍵", "🧃", "🥤", "🧋", "🍶", "🍺", "🍻", "🥂", "🍷", "🥃", "🍸", "🍹", "🍾", "🧊"
        )
    ),
    EmojiCategoryData(
        name = "Activities",
        iconEmoji = "⚽",
        emojis = listOf(
            "⚽", "🏀", "🏈", "⚾", "🥎", "🎾", "🏐", "🏉", "🥏", "🎱", "🪀", "🏓", "🏸", "🏒", "🏑", "🥍", "🏏", "🪃", "🥅", "⛳", "🪁", "🏹", "🎣", "🤿", "🥊", "🥋", "🎽", "🛹", "🛼", "🛷", "⛸️", "🥌", "🎿", "⛷️", "🏂", "🪂", "🏋️", "🤼", "🤸", "⛹️", "🤺", "🤾", "🏌️", "🏇", "🧘", "🏄", "🏊", "🤽", "🚣", "🧗", "🚵", "🚴", "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "🎟️", "🎫", "🎪", "🤹", "🎭", "🎨", "🎬", "🎤", "🎧", "🎼", "🎵", "🎶", "🥁", "🎷", "🎺", "🎸", "🪕", "🎻", "🎲", "♟️", "🎯", "🎮", "🎰", "🧩"
        )
    ),
    EmojiCategoryData(
        name = "Travel & Places",
        iconEmoji = "✈️",
        emojis = listOf(
            "🚗", "🚕", "🚙", "🚌", "🏣", "🚒", "🚑", "🚓", "🏎️", "🚚", "🚛", "🚜", "🦯", "🦽", "🦼", "🛴", "🚲", "🛵", "🏍️", "🛺", "🚨", "🚔", "🚘", "✈️", "🛫", "🛬", "🪂", "💺", "🚁", "🚟", "🚡", "🛰️", "🚀", "🛸", "🚤", "⛵", "🛶", "🛥️", "🛳️", "⚓", "🚧", "⛽", "🚦", "🚥", "🛑", "⛩️", "🎡", "🎢", "🎠", "🏗️", "🌁", "🗼", "🗽", "⛲", "🗿", "🌋", "⛰️", "🏔️", "🏕️", "🏖️", "🏜️", "🏝️", "🏙️", "🌆", "🌇", "🌃", "🌉", "🌌"
        )
    ),
    EmojiCategoryData(
        name = "Objects & Symbols",
        iconEmoji = "💡",
        emojis = listOf(
            "⌚", "📱", "📲", "💻", "⌨️", "🖥️", "🖨️", "🖱️", "🖲️", "🕹️", "🗜️", "💽", "💾", "💿", "📀", "📷", "📸", "📹", "🎥", "📽️", "🎞️", "📞", "☎️", "📟", "📠", "📺", "📻", "🎙️", "🎚️", "🎛️", "⏱️", "⏲️", "⏰", "🕰️", "⌛", "⏳", "📡", "🔋", "🔌", "💡", "🔦", "🕯️", "🪔", "🧯", "🛢️", "💸", "💵", "💴", "💶", "💷", "🪙", "💰", "💳", "💎", "⚖️", "🪜", "🧰", "🪛", "🔧", "🔨", "⚒️", "🛠️", "⛏️", "🪓", "🔑", "🗝️", "🔒", "🔓", "🔏", "🔐"
        )
    )
)

/**
 * Categorized Emoji Picker panel featuring multi-category tabs, responsive grid layout,
 * and tap interactions to insert emojis into the text input.
 */
@Composable
fun EmojiPickerPanel(
    onEmojiSelected: (String) -> Unit,
    onBackspace: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false
) {
    var selectedCategoryIndex by remember { mutableIntStateOf(0) }

    val bgColor = if (isDarkTheme) Color(0xFF1F2C34) else Color(0xFFF0F2F5)
    val iconTint = if (isDarkTheme) Color(0xFF8696A0) else Color(0xFF667781)
    val brandGreen = Color(0xFF00A884)

    val currentCategory = defaultEmojiCategories.getOrElse(selectedCategoryIndex) { defaultEmojiCategories[0] }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 250.dp)
            .liquidGlass(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                alpha = if (isDarkTheme) 0.72f else 0.90f,
                borderAlpha = 0.45f,
                tint = if (isDarkTheme) Color(0xFF1F2C34) else Color.White,
                specularHighlight = true
            )
            .padding(top = 4.dp, bottom = 6.dp)
            .testTag("emoji_picker_panel")
    ) {
        // Category Tabs & Actions Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(defaultEmojiCategories) { index, category ->
                    val isSelected = index == selectedCategoryIndex
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) brandGreen.copy(alpha = 0.2f)
                                else Color.Transparent
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) brandGreen else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                selectedCategoryIndex = index
                            }
                            .semantics { contentDescription = "Category: ${category.name}" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = category.iconEmoji,
                            fontSize = 18.sp
                        )
                    }
                }
            }

            if (onBackspace != null) {
                IconButton(
                    onClick = onBackspace,
                    modifier = Modifier.semantics { contentDescription = "Backspace Emoji" }
                ) {
                    Icon(
                        imageVector = Icons.Default.Backspace,
                        contentDescription = "Backspace",
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            color = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
            thickness = 0.8.dp,
            modifier = Modifier.padding(vertical = 2.dp)
        )

        // Emoji Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(currentCategory.emojis, key = { it }) { emoji ->
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onEmojiSelected(emoji) }
                        .testTag("emoji_item_$emoji"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emoji,
                        fontSize = 22.sp
                    )
                }
            }
        }
    }
}

/**
 * A reusable MessageInput component containing a text field, an emoji picker toggle,
 * optional media attachments, and a send button designed for chat interfaces.
 * Invokes [onSend] when submitting a message, saving the content to Firestore and Room.
 */
@Composable
fun MessageInput(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Message",
    onAttachClick: (() -> Unit)? = null,
    onCameraClick: (() -> Unit)? = null,
    onEmojiClick: (() -> Unit)? = null,
    showEmojiPicker: Boolean = false,
    onToggleEmojiPicker: (() -> Unit)? = null,
    onEmojiSelected: ((String) -> Unit)? = null,
    isDarkTheme: Boolean = false,
    enabled: Boolean = true,
    accentStartColor: Color = Color(0xFF00A884),
    accentEndColor: Color = Color(0xFF00C896)
) {
    var internalShowEmojiPicker by remember { mutableStateOf(false) }
    val isEmojiPickerVisible = showEmojiPicker || internalShowEmojiPicker

    val inputBgColor = if (isDarkTheme) Color(0xFF1F2C34) else Color.White
    val contentColor = if (isDarkTheme) Color(0xFF8696A0) else Color(0xFF667781)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111B21)
    val brandGreen = Color(0xFF00A884)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Text Input Field Container (Apple Liquid Glass capsule)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlass(
                        shape = CircleShape,
                        alpha = if (isDarkTheme) 0.62f else 0.86f,
                        borderAlpha = 0.48f,
                        tint = if (isDarkTheme) Color(0xFF1F2C34) else Color.White,
                        specularHighlight = true
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Emoji Picker Toggle Button
                IconButton(
                    onClick = {
                        if (onToggleEmojiPicker != null) {
                            onToggleEmojiPicker()
                        } else if (onEmojiClick != null) {
                            onEmojiClick()
                        } else {
                            internalShowEmojiPicker = !internalShowEmojiPicker
                        }
                    },
                    enabled = enabled,
                    modifier = Modifier
                        .semantics { contentDescription = "Toggle Emoji Picker" }
                        .testTag("emoji_picker_button")
                ) {
                    Icon(
                        imageVector = if (isEmojiPickerVisible) Icons.Default.Keyboard else Icons.Default.SentimentSatisfiedAlt,
                        contentDescription = null,
                        tint = if (isEmojiPickerVisible) brandGreen else contentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Input Text Field
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    enabled = enabled,
                    textStyle = TextStyle(
                        color = textColor,
                        fontSize = 16.sp
                    ),
                    cursorBrush = SolidColor(brandGreen),
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .semantics { contentDescription = "Message Input Field" }
                        .testTag("message_input_text_field"),
                    maxLines = 6,
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = contentColor,
                                    fontSize = 16.sp
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                // Optional Attachment Button
                if (onAttachClick != null) {
                    IconButton(
                        onClick = onAttachClick,
                        enabled = enabled,
                        modifier = Modifier
                            .semantics { contentDescription = "Attach File or Media" }
                    ) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(135f)
                        )
                    }
                }

                // Optional Camera Button
                if (onCameraClick != null) {
                    IconButton(
                        onClick = onCameraClick,
                        enabled = enabled,
                        modifier = Modifier
                            .semantics { contentDescription = "Take Photo or Video" }
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Send Button / Voice Message Button (Apple Liquid Glass Accent with spring morphing)
            val canSend = text.isNotBlank()
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassAccent(
                        shape = CircleShape,
                        startColor = accentStartColor,
                        endColor = accentEndColor,
                        alpha = if (enabled) 0.95f else 0.5f,
                        borderAlpha = 0.65f
                    )
                    .liquidClickable(
                        enabled = enabled,
                        onClick = {
                            if (canSend) {
                                val messageToSend = text
                                onSend(messageToSend)
                                if (internalShowEmojiPicker) {
                                    internalShowEmojiPicker = false
                                }
                            } else {
                                onSend("")
                            }
                        }
                    )
                    .semantics {
                        contentDescription = if (canSend) "Send Message" else "Record Voice Message"
                    }
                    .testTag("send_message_button"),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = canSend,
                    label = "send_mic_morph",
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.72f,
                            animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)
                        ) + fadeIn(animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(150))) togetherWith
                            (scaleOut(
                                targetScale = 0.72f,
                                animationSpec = tween(120)
                            ) + fadeOut(animationSpec = tween(120)))
                    }
                ) { isSend ->
                    Icon(
                        imageVector = if (isSend) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Animated Emoji Picker Panel
        AnimatedVisibility(
            visible = isEmojiPickerVisible,
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(230)
            ) + fadeIn(animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(180)),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = com.example.ui.theme.LiquidMotion.fluidTween(190)
            ) + fadeOut(animationSpec = tween(140))
        ) {
            EmojiPickerPanel(
                onEmojiSelected = { emoji ->
                    if (onEmojiSelected != null) {
                        onEmojiSelected(emoji)
                    } else {
                        onTextChange(text + emoji)
                    }
                },
                onBackspace = {
                    if (text.isNotEmpty()) {
                        onTextChange(text.dropLast(1))
                    }
                },
                isDarkTheme = isDarkTheme
            )
        }
    }
}

/**
 * Stateful overload of [MessageInput] that manages its own text state internally
 * and invokes [onSendMessage] with the message text when the send button is clicked.
 */
@Composable
fun MessageInput(
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Message",
    onAttachClick: (() -> Unit)? = null,
    onCameraClick: (() -> Unit)? = null,
    isDarkTheme: Boolean = false,
    enabled: Boolean = true,
    accentStartColor: Color = Color(0xFF00A884),
    accentEndColor: Color = Color(0xFF00C896)
) {
    var textInput by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }

    MessageInput(
        text = textInput,
        onTextChange = { textInput = it },
        onSend = { message ->
            if (message.isNotBlank()) {
                onSendMessage(message)
                textInput = ""
                showEmojiPicker = false
            } else {
                onSendMessage(message)
            }
        },
        modifier = modifier,
        placeholder = placeholder,
        onAttachClick = {
            showEmojiPicker = false
            onAttachClick?.invoke()
        },
        onCameraClick = {
            showEmojiPicker = false
            onCameraClick?.invoke()
        },
        showEmojiPicker = showEmojiPicker,
        onToggleEmojiPicker = { showEmojiPicker = !showEmojiPicker },
        onEmojiSelected = { emoji ->
            textInput += emoji
        },
        isDarkTheme = isDarkTheme,
        enabled = enabled,
        accentStartColor = accentStartColor,
        accentEndColor = accentEndColor
    )
}
