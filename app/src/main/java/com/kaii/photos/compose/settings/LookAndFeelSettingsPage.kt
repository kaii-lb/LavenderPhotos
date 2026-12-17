package com.kaii.photos.compose.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.kaii.photos.LocalNavController
import com.kaii.photos.PhotosApplication
import com.kaii.photos.R
import com.kaii.photos.compose.dialogs.settings.DateFormatDialog
import com.kaii.photos.compose.dialogs.settings.TopBarDetailsFormatDialog
import com.kaii.photos.compose.widgets.PreferenceRowWithCustomBody
import com.kaii.photos.compose.widgets.PreferencesRow
import com.kaii.photos.compose.widgets.PreferencesSeparatorText
import com.kaii.photos.compose.widgets.PreferencesSwitchRow
import com.kaii.photos.compose.widgets.popup_choosers.LanguagePickerPopup
import com.kaii.photos.helpers.DisplayDateFormat
import com.kaii.photos.helpers.RowPosition
import com.kaii.photos.helpers.Screens
import com.kaii.photos.helpers.TextStylingConstants
import com.kaii.photos.helpers.TopBarDetailsFormat
import com.kaii.photos.widgets.LanguagePicker
import com.kaii.photos.widgets.LanguagePickerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.ExperimentalTime

@Composable
fun LookAndFeelSettingsPage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = PhotosApplication.appModule.settings.lookAndFeel

    val displayDateFormat by settings.getDisplayDateFormat().collectAsStateWithLifecycle(initialValue = DisplayDateFormat.Default)
    val useRoundedCorners by settings.getUseRoundedCorners().collectAsStateWithLifecycle(initialValue = false)
    val showExtraSecureEntry by settings.getShowExtraSecureNav().collectAsStateWithLifecycle(initialValue = false)
    val columnSize by settings.getColumnSize().collectAsStateWithLifecycle(initialValue = 3)
    val albumColumnSize by settings.getAlbumColumnSize().collectAsStateWithLifecycle(initialValue = 2)
    val topBarDetailsFormat by settings.getTopBarDetailsFormat().collectAsStateWithLifecycle(initialValue = TopBarDetailsFormat.FileName)
    val useBlackBackground by settings.getUseBlackBackgroundForViews().collectAsStateWithLifecycle(initialValue = false)
    val blurViews by settings.getBlurViews().collectAsStateWithLifecycle(initialValue = false)
    val showAppName by settings.getShowAppName().collectAsStateWithLifecycle(initialValue = true)
    val vibrateOnMediaClick by settings.getVibrateOnMediaClick().collectAsStateWithLifecycle(initialValue = false)

    LookAndFeelSettingsPageImpl(
        navController = LocalNavController.current,
        languagePickerState = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                LanguagePickerState(context)
            } else {
                null
            }
        },
        displayDateFormat = { displayDateFormat },
        useRoundedCorners = { useRoundedCorners },
        showExtraSecureEntry = { showExtraSecureEntry },
        columnSize = { columnSize },
        albumColumnSize = { albumColumnSize },
        topBarDetailsFormat = { topBarDetailsFormat },
        useBlackBackground = { useBlackBackground },
        blurViews = { blurViews },
        showAppName = { showAppName },
        vibrateOnMediaClick = { vibrateOnMediaClick },
        modifier = modifier,
        setDisplayDateFormat = settings::setDisplayDateFormat,
        setUseRoundedCorners = settings::setUseRoundedCorners,
        setShowExtraSecureNav = settings::setShowExtraSecureNav,
        setColumnSize = settings::setColumnSize,
        setAlbumColumnSize = settings::setAlbumColumnSize,
        setTopBarDetailsFormat = settings::setTopBarDetailsFormat,
        setUseBlackBackground = settings::setUseBlackBackgroundForViews,
        setBlurViews = settings::setBlurViews,
        setShowAppName = settings::setShowAppName,
        setVibrateOnMediaClick = settings::setVibrateOnMediaClick
    )
}

@Preview
@Composable
private fun LookAndFeelSettingsPagePreview() {
    LookAndFeelSettingsPageImpl(
        navController = rememberNavController(),
        languagePickerState = remember {
            object : LanguagePicker {
                override val query = ""
                override val currentLanguage = LanguagePicker.Language("en")
                override val languages = MutableStateFlow(listOf(currentLanguage)).asStateFlow()

                override fun search(query: String) {}

                override fun choose(language: LanguagePicker.Language) {}
            }
        },
        displayDateFormat = { DisplayDateFormat.Default },
        useRoundedCorners = { false },
        showExtraSecureEntry = { false },
        columnSize = { 3 },
        albumColumnSize = { 2 },
        topBarDetailsFormat = { TopBarDetailsFormat.FileName },
        useBlackBackground = { false },
        blurViews = { false },
        showAppName = { true },
        vibrateOnMediaClick = { true },
        modifier = Modifier,
        setDisplayDateFormat = {},
        setUseRoundedCorners = {},
        setShowExtraSecureNav = {},
        setColumnSize = {},
        setAlbumColumnSize = {},
        setTopBarDetailsFormat = {},
        setUseBlackBackground = {},
        setBlurViews = {},
        setShowAppName = {},
        setVibrateOnMediaClick = {}
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalTime::class)
@Composable
private fun LookAndFeelSettingsPageImpl(
    navController: NavController,
    languagePickerState: LanguagePicker?,
    displayDateFormat: () -> DisplayDateFormat,
    useRoundedCorners: () -> Boolean,
    showExtraSecureEntry: () -> Boolean,
    columnSize: () -> Int,
    albumColumnSize: () -> Int,
    topBarDetailsFormat: () -> TopBarDetailsFormat,
    useBlackBackground: () -> Boolean,
    blurViews: () -> Boolean,
    showAppName: () -> Boolean,
    vibrateOnMediaClick: () -> Boolean,
    modifier: Modifier,
    setDisplayDateFormat: (value: DisplayDateFormat) -> Unit,
    setUseRoundedCorners: (value: Boolean) -> Unit,
    setShowExtraSecureNav: (value: Boolean) -> Unit,
    setColumnSize: (value: Int) -> Unit,
    setAlbumColumnSize: (value: Int) -> Unit,
    setTopBarDetailsFormat: (value: TopBarDetailsFormat) -> Unit,
    setUseBlackBackground: (value: Boolean) -> Unit,
    setBlurViews: (value: Boolean) -> Unit,
    setShowAppName: (value: Boolean) -> Unit,
    setVibrateOnMediaClick: (value: Boolean) -> Unit
) {
    Scaffold(
        topBar = {
            LookAndFeelSettingsTopBar(navController = navController)
        },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.Start
        ) {
            item {
                PreferencesSeparatorText(stringResource(id = R.string.settings_theme))
            }

            item {
                PreferencesRow(
                    title = stringResource(id = R.string.look_and_feel_colors),
                    summary = stringResource(id = R.string.look_and_feel_colors_desc),
                    iconResID = R.drawable.paintbrush,
                    position = RowPosition.Single,
                    showBackground = false,
                    goesToOtherPage = true
                ) {
                    navController.navigate(Screens.Settings.MainPage.LookAndFeel.ColorAndStyle)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && languagePickerState != null) {
                item {
                    PreferencesSeparatorText(stringResource(id = R.string.look_and_feel_language))
                }

                item {
                    var showList by remember { mutableStateOf(false) }

                    if (showList) {
                        LanguagePickerPopup(
                            state = languagePickerState
                        ) {
                            showList = false
                        }
                    }

                    PreferencesRow(
                        title = stringResource(id = R.string.look_and_feel_app_language),
                        summary = stringResource(id = R.string.look_and_feel_app_language_desc, languagePickerState.currentLanguage.localName),
                        iconResID = R.drawable.translate,
                        position = RowPosition.Single,
                        showBackground = false,
                        goesToOtherPage = true
                    ) {
                        showList = true
                    }
                }
            }

            item {
                PreferencesSeparatorText(stringResource(id = R.string.look_and_feel_styling_separator))
            }

            item {
                PreferencesSwitchRow(
                    title = stringResource(id = R.string.look_and_feel_show_app_name),
                    summary = stringResource(id = R.string.look_and_feel_show_app_name_desc),
                    position = RowPosition.Single,
                    iconResID = R.drawable.visibility,
                    showBackground = false,
                    checked = showAppName(),
                    onSwitchClick = setShowAppName
                )
            }

            item {
                var showDateFormatDialog by remember { mutableStateOf(false) }

                var currentDate by remember {
                    mutableStateOf(
                        value = Clock.System.now()
                            .toLocalDateTime(TimeZone.currentSystemDefault())
                            .date
                            .toJavaLocalDate()
                            .format(displayDateFormat().format)
                    )
                }

                LaunchedEffect(displayDateFormat()) {
                    currentDate = Clock.System.now()
                        .toLocalDateTime(TimeZone.currentSystemDefault())
                        .date
                        .toJavaLocalDate()
                        .format(displayDateFormat().format)
                }

                if (showDateFormatDialog) {
                    DateFormatDialog(
                        setDisplayDateFormat = setDisplayDateFormat,
                        onDismiss = { showDateFormatDialog = false }
                    )
                }

                PreferencesRow(
                    title = stringResource(id = R.string.look_and_feel_date_format),
                    summary = currentDate,
                    iconResID = R.drawable.calendar_month,
                    position = RowPosition.Single,
                    showBackground = false,
                    goesToOtherPage = true
                ) {
                    showDateFormatDialog = true
                }
            }

            item {
                val context = LocalContext.current
                var showDialog by remember { mutableStateOf(false) }

                val format by rememberUpdatedState(topBarDetailsFormat())
                var currentDate by remember {
                    mutableStateOf(
                        format.format(context, "Screenshot.png", Clock.System.now().epochSeconds)
                    )
                }

                LaunchedEffect(format) {
                    currentDate = format.format(context, "Screenshot.png", Clock.System.now().epochSeconds)
                }

                if (showDialog) {
                    TopBarDetailsFormatDialog(
                        setTopBarDetailsFormat = setTopBarDetailsFormat,
                        onDismiss = { showDialog = false }
                    )
                }

                PreferencesRow(
                    title = stringResource(id = R.string.look_and_feel_image_details_format),
                    summary = currentDate,
                    iconResID = R.drawable.maybe_megapixel,
                    position = RowPosition.Single,
                    showBackground = false,
                    goesToOtherPage = true
                ) {
                    showDialog = true
                }
            }

            item {
                PreferencesSwitchRow(
                    title = stringResource(id = R.string.look_and_feel_rounded_corners),
                    summary = stringResource(id = R.string.look_and_feel_rounded_corners_desc),
                    position = RowPosition.Single,
                    iconResID = R.drawable.rounded_corner,
                    showBackground = false,
                    checked = useRoundedCorners(),
                    onSwitchClick = setUseRoundedCorners
                )
            }

            item {
                PreferencesSeparatorText(
                    text = stringResource(id = R.string.look_and_feel_nav)
                )
            }

            item {
                PreferencesSwitchRow(
                    title = stringResource(id = R.string.look_and_feel_extra_secure_nav),
                    summary = stringResource(id = R.string.look_and_feel_extra_secure_nav_desc),
                    position = RowPosition.Single,
                    iconResID = R.drawable.door_open,
                    showBackground = false,
                    checked = showExtraSecureEntry(),
                    onSwitchClick = setShowExtraSecureNav
                )
            }

            item {
                PreferencesSwitchRow(
                    title = stringResource(id = R.string.look_and_feel_vibrate_on_media_click),
                    summary = stringResource(id = R.string.look_and_feel_vibrate_on_media_click_desc),
                    position = RowPosition.Single,
                    iconResID = R.drawable.mobile_vibrate,
                    showBackground = false,
                    checked = vibrateOnMediaClick(),
                    onSwitchClick = setVibrateOnMediaClick
                )
            }

            item {
                PreferencesSeparatorText(
                    text = stringResource(id = R.string.look_and_feel_grids)
                )
            }

            item {
                var currentState by remember { mutableIntStateOf(columnSize()) }
                val interactionSource = remember { MutableInteractionSource() }
                LaunchedEffect(interactionSource) {
                    delay(100.milliseconds)
                    currentState = columnSize()
                    interactionSource.interactions.collectLatest {
                        if (it is PressInteraction.Release) {
                            currentState = columnSize()
                        }
                    }
                }

                PreferenceRowWithCustomBody(
                    icon = R.drawable.grid_view,
                    title = stringResource(id = R.string.look_and_feel_column_size, currentState)
                ) {
                    Slider(
                        value = currentState.toFloat(),
                        onValueChange = {
                            currentState = it.roundToInt()
                            setColumnSize(it.roundToInt())
                        },
                        steps = 3,
                        valueRange = 2f..6f,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .height(16.dp)
                                    .width(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        },
                        interactionSource = interactionSource,
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                    )
                }
            }

            item {
                var currentState by remember { mutableIntStateOf(albumColumnSize()) }
                val interactionSource = remember { MutableInteractionSource() }
                LaunchedEffect(interactionSource) {
                    delay(100.milliseconds)
                    currentState = albumColumnSize()
                    interactionSource.interactions.collectLatest {
                        if (it is PressInteraction.Release) {
                            currentState = albumColumnSize()
                        }
                    }
                }

                PreferenceRowWithCustomBody(
                    icon = R.drawable.gallery_thumbnail,
                    title = stringResource(id = R.string.look_and_feel_album_column_size, currentState)
                ) {
                    Slider(
                        value = currentState.toFloat(),
                        onValueChange = {
                            currentState = it.roundToInt()
                            setAlbumColumnSize(it.roundToInt())
                        },
                        steps = 1,
                        valueRange = 2f..4f,
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .height(16.dp)
                                    .width(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        },
                        interactionSource = interactionSource,
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                    )
                }
            }

            item {
                PreferencesSeparatorText(
                    text = stringResource(id = R.string.look_and_feel_views)
                )
            }

            item {
                PreferencesSwitchRow(
                    title = stringResource(id = R.string.look_and_feel_use_black_background),
                    summary = stringResource(id = R.string.look_and_feel_use_black_background_desc),
                    position = RowPosition.Single,
                    iconResID = R.drawable.texture,
                    showBackground = false,
                    checked = useBlackBackground(),
                    onSwitchClick = {
                        setUseBlackBackground(it)
                        setBlurViews(false)
                    }
                )
            }

            item {
                PreferencesSwitchRow(
                    title = stringResource(id = R.string.look_and_feel_views_blur),
                    summary = stringResource(id = R.string.look_and_feel_views_blur_desc),
                    position = RowPosition.Single,
                    iconResID = R.drawable.lens_blur,
                    showBackground = false,
                    checked = blurViews(),
                    onSwitchClick = {
                        setBlurViews(it)
                        setUseBlackBackground(false)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LookAndFeelSettingsTopBar(
    navController: NavController
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(id = R.string.settings_look_and_feel),
                fontSize = TextUnit(TextStylingConstants.EXTRA_EXTRA_LARGE_TEXT_SIZE, TextUnitType.Sp)
            )
        },
        navigationIcon = {
            IconButton(
                onClick = {
                    navController.popBackStack()
                },
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.back_arrow),
                    contentDescription = stringResource(id = R.string.return_to_previous_page),
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .size(24.dp)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}
