def first_run(ui):
    ui.launch()
    ui.see('Welcome to JeeveAstro')
    ui.tap('English, English')
    ui.see('Before we begin')
    ui.see('Agree & continue')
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
    ui.see('12:00', exact=False)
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
    ui.scroll_to('Your day')
    ui.scroll_to('Panchang')
    ui.scroll_to('Chennai, Tamil Nadu')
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


def test_profile_without_name_shows_prompt_not_form_hint(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.tap('Profile')
    ui.see('My details')
    ui.see('Add your name')
    ui.gone('Name (optional)')


def test_profile_settings_title_stays_on_one_line(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.tap('Profile')
    ui.scroll_to('Help & feedback')
    hint_height = ui.scroll_to('Language, reminder, chart style').size['height']
    title = ui.scroll_to('Settings')
    assert title.text == 'Settings'
    assert title.size['height'] < 2 * hint_height


def test_match_tab_opens(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.tap('Match')
    ui.see('Kundli Matching')
    ui.see('Groom')
    ui.scroll_to('Select date')
    ui.scroll_to('Bride')


def test_match_shows_score_without_scrolling(ui):
    first_run(ui)
    enter_birth(ui)
    ui.tap('Continue')
    ui.tap('Match')
    ui.scroll_to('Me').click()
    ui.scroll_to('Select date').click()
    ui.see('January 1995')
    ui.tap('Sunday, January 15, 1995')
    ui.tap('OK')
    ui.scroll_to('Select time').click()
    ui.see('Select hour')
    ui.tap('OK')
    ui.scroll_to('Place of birth').click()
    ui.type('Madurai')
    ui.tap('Tamil Nadu')
    ui.scroll_to('Check Compatibility').click()
    ui.see('28.0')
    ui.see('/ 36 gunas')
