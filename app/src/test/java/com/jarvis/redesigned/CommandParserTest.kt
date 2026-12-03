package com.jarvis.redesigned

import com.jarvis.redesigned.core.engine.CommandParser
import com.jarvis.redesigned.core.engine.ParsedCommand
import com.jarvis.redesigned.core.engine.VolumeAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesAppLaunch() {
        val result = CommandParser.parse("Open YouTube")
        assertEquals(ParsedCommand.OpenApp("YouTube"), result)
    }

    @Test
    fun parsesFlashlightCommands() {
        assertEquals(ParsedCommand.Flashlight(true), CommandParser.parse("turn on flashlight"))
        assertEquals(ParsedCommand.Flashlight(false), CommandParser.parse("torch off"))
        assertEquals(ParsedCommand.Flashlight(null), CommandParser.parse("flashlight"))
    }

    @Test
    fun parsesTimerInMinutes() {
        val result = CommandParser.parse("set timer 5 minutes for tea")
        assertEquals(ParsedCommand.SetTimer(300, "tea"), result)
    }

    @Test
    fun parsesAlarmWithMeridiem() {
        val result = CommandParser.parse("set alarm 7:30 pm for workout")
        assertEquals(ParsedCommand.SetAlarm(19, 30, "workout"), result)
    }

    @Test
    fun parsesVolumeAndBrightness() {
        assertEquals(
            ParsedCommand.Volume(VolumeAction.SET_PERCENT, 65),
            CommandParser.parse("set volume to 65%")
        )
        assertEquals(
            ParsedCommand.Brightness(40),
            CommandParser.parse("brightness 40%")
        )
    }

    @Test
    fun handsOffComplexConversationToAi() {
        val result = CommandParser.parse("Explain quantum entanglement simply")
        assertTrue(result is ParsedCommand.Unmatched)
    }
}
