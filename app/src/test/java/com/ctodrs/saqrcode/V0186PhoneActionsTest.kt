package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.core.agent.ToolRegistry
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.services.device.PhoneActions
import com.ctodrs.saqrcode.services.device.ScreenReader
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class V0186PhoneActionsTest {
    private fun p(s: String) = PhoneActions.plan(JSONObject(s))
    @Test fun validPlans() {
        assertTrue(p("""{"action":"open_app","app":"WhatsApp"}""").ok)
        assertEquals("Set an alarm for 07:05", p("""{"action":"alarm","hour":7,"minute":5}""").summary)
        assertTrue(p("""{"action":"timer","seconds":600}""").ok)
        assertTrue(p("""{"action":"settings","page":"wifi"}""").ok)
        assertTrue(p("""{"action":"message","text":"late 15 min","to":"+966500000000"}""").summary.contains("you press send"))
        assertTrue(p("""{"action":"dial","number":"+966 50 000 0000"}""").ok)
        assertTrue(p("""{"action":"web","url":"https://example.com"}""").ok)
    }
    @Test fun invalidPlans() {
        assertFalse(p("""{"action":"alarm","hour":25}""").ok)
        assertFalse(p("""{"action":"timer","seconds":0}""").ok)
        assertFalse(p("""{"action":"settings","page":"root"}""").ok)
        assertFalse(p("""{"action":"web","url":"javascript:alert(1)"}""").ok)
        assertFalse(p("""{"action":"dial","number":"abc"}""").ok)
        assertFalse(p("""{"action":"format"}""").ok)
    }
    @Test fun screenParserKeepsReadableAndHidesPasswords() {
        val xml = """<hierarchy><node text="Sign in" class="android.widget.Button" clickable="true" password="false"/>
            <node text="" content-desc="Menu" class="android.widget.ImageView" clickable="true"/>
            <node text="hunter2" class="android.widget.EditText" password="true"/>
            <node text="Email" class="android.widget.EditText" password="false"/>
            <node text="" class="android.view.View"/></hierarchy>"""
        val out = ScreenReader.parse(xml)
        assertTrue(out.contains("[tap] Sign in")); assertTrue(out.contains("[tap] Menu"))
        assertTrue(out.contains("[input] Email")); assertFalse(out.contains("hunter2")); assertTrue(out.contains("(hidden)"))
        assertTrue(ScreenReader.parse("nothing").startsWith("No readable"))
    }
    @Test fun toolsRegistered() {
        assertNotNull(ToolRegistry.get(Tools.PHONE_DO)); assertNotNull(ToolRegistry.get(Tools.SCREEN_READ))
        assertEquals(1, Tools.specs.count { it.name == Tools.PHONE_DO })
    }
}
