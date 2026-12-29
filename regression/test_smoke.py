def first_run(ui):
    ui.launch()
    ui.see('Welcome to JeeveAstro')
    ui.tap('English, English')
    ui.see('Before we begin')
    ui.d.find_element('-android uiautomator',
                      'new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().text("Agree & continue"))')
    ui.tap('Agree & continue')
    ui.see('Life timeline')
    ui.tap('Next')
    ui.see('Marriage matching')
    ui.tap('Next')
    ui.see('Start with your birth details')
    ui.tap('Get started')
    ui.see('Your birth details')


def enter_birth(ui):
    ui.tap('Select date')
    ui.see('January 1995')
    ui.tap('Sunday, January 15, 1995')
    ui.tap('OK')
    ui.see('15 Jan 1995')
    ui.tap('Select time')
    ui.see('Select hour')
    ui.tap('OK')
    ui.see('12:00 pm')
    ui.tap('Place of birth')
    ui.type('Chennai')
    ui.tap('Tamil Nadu')
    ui.tap('Get my readings')


def test_birth_details_give_known_chart(ui):
    first_run(ui)
    enter_birth(ui)
    ui.see('Your cosmic profile')
    ui.see('Gemini')
    ui.see('Ardra')
    ui.see('Pada 2 · ruled by Rahu')
    ui.see('Aries')
    ui.see('Air (Vayu)')


def test_kundli_tab_matches_profile(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.see('Your day')
    ui.d.find_element('-android uiautomator',
                      'new UiScrollable(new UiSelector().scrollable(true)).scrollIntoView(new UiSelector().text("Chennai, Tamil Nadu"))')
    ui.see('Panchang')
    ui.see('Chennai, Tamil Nadu')
    ui.tap('Kundli')
    ui.see('Your basics')
    ui.see('Aries')
    ui.see('Gemini')
    ui.see('Ardra')
    ui.see('Capricorn')


def test_free_reading_opens(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.tap('Readings')
    ui.see('Your readings')
    ui.tap('Open Personality reading')
    ui.see('Overview')
    ui.see('out of 100', exact=False)


def test_match_tab_opens(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.tap('Match')
    ui.see('Kundli Matching')
    ui.see('Groom')
    ui.see('Bride')
