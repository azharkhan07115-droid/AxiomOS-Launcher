package dev.vitreo.launcher

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.vitreo.launcher.ui.SpaceActivity
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpaceDeviceTest {
    @get:Rule val compose = createEmptyComposeRule()
    private fun input(v:String) { compose.onNode(hasSetTextAction()).performTextReplacement(v) }
    private fun pin(digits:String) { digits.forEach { click(it.toString()) } }
    private fun click(s:String) { compose.onNodeWithText(s).performScrollTo().performClick() }
    private fun expect(s:String) {
        compose.waitUntil(30000) { compose.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun enrollmentAndRelock() {
        ActivityScenario.launch(SpaceActivity::class.java).use {
            expect("Create a lock")
            click("Pattern")
            expect("Connect at least four dots")
            click("Password")
            input("A long test phrase")
            click("Continue")
            expect("Confirm Password")
            input("This does not match")
            click("Set lock")
            expect("Didn’t match. Start again.")
            click("PIN")
            pin("6")
            click("Delete")
            pin("143257")
            click("Continue")
            pin("143257")
            click("Set lock")
            expect("Edit shortcuts")
        }
        ActivityScenario.launch(SpaceActivity::class.java).use {
            expect("Enter PIN")
            compose.onNodeWithText("Edit shortcuts").assertDoesNotExist()
            pin("143258")
            click("Unlock")
            expect("Incorrect PIN.")
            compose.onNodeWithText("Edit shortcuts").assertDoesNotExist()
            pin("143257")
            click("Unlock")
            expect("Edit shortcuts")
        }
    }
}
