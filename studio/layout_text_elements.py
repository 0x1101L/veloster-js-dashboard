"""IDs whose per-element font settings are currently connected to renderers.

This list is deliberately limited to connected drawing paths. Expand it together
with renderer coverage, not by guessing from the displayed text.
"""
SHELL_CLOCK = ["shell.clock.top", "shell.clock.left"]
SHELL_MENU = ["shell.menu." + location + "." + item
              for location in ("top", "left")
              for item in ("performance", "overview", "f1", "gauges", "graphs", "settings", "back")]
SHELL_MEDIA = ["shell.media." + item for item in
               ("source", "title", "artist", "position", "duration", "compact.source_artist", "compact.title")]
SHELL_MEDIA += ["shell.media.art.icon", "shell.media.compact.art.icon"]
SHELL_MEDIA += ["shell.media." + mode + ".transport." + action for mode in ("compact",) for action in ("previous", "play", "next")]
SHELL_MEDIA += ["shell.media.transport." + action for action in ("previous", "play", "next")]
SHELL_NOTICE = ["shell.notice." + item for item in
                ("source", "title", "artist", "position", "duration", "separator", "art.icon", "art.label")]
F1 = (["f1." + section + "." + item for section in ("shift", "speed", "rpm", "boost", "oil", "pedal", "brake")
       for item in ("title", "value", "unit")]
      + ["f1.gear." + item for item in ("title", "value", "vehicle")]
      + ["f1.temperatures." + section + "." + item for section in ("coolant", "intake")
         for item in ("title", "value", "unit")])
OVERVIEW = (["overview.signal." + str(i) + "." + item for i in range(36) for item in ("title", "value", "unit")]
            + ["overview.card." + kind + "." + item for kind in ("tire_pressure", "stability", "fuel_economy", "dct_temperature")
               for item in ("title", "unit")]
            + ["overview.card." + kind + "." + item + "." + key
               for kind, keys in (("tire_pressure", ("front_left", "front_right", "rear_left", "rear_right")),
                                  ("stability", ("tcs", "esc", "abs")), ("fuel_economy", ("cluster", "range")),
                                  ("dct_temperature", ("single", "left", "right")))
               for item in ("label", "value") for key in keys])
OVERVIEW += ["overview.card.tire_pressure.title_unit", "overview.card.fuel_economy.unit.cluster", "overview.card.fuel_economy.unit.range"]
GRAPHS = (["graphs.hint", "graphs.period.one_minute", "graphs.period.five_minutes"]
          + ["graphs.instance.graph_" + str(slot + 1) + "." + item for slot in range(3)
             for item in ("title", "value", "unit", "axis.max", "axis.middle", "axis.min", "time.start", "time.middle", "time.now")])
GRAPH_SCOPES = ["graphs.instance.graph_" + str(i) for i in range(1, 4)]
GAUGES = (["gauges.hint", "gauges.toggle"]
          + ["gauges.instance.gauge_" + str(i) + "." + item for i in range(1, 13)
             for item in ("title", "value", "unit", "axis.min", "axis.max")])
GAUGE_SCOPES = (["gauges.kind." + kind for kind in ("round", "bar", "digital")]
                + ["gauges.instance.gauge_" + str(i) for i in range(1, 13)])
PERFORMANCE = ["performance." + item for item in (
    "header.badge", "header.title", "header.vehicle", "battery.title", "engine.title", "engine.unit",
    "engine.value", "engine.axis.min", "engine.axis.max", "gear.title", "gear.value", "gear.label",
    "speed.title", "speed.value", "speed.unit", "force.title")]
PERFORMANCE += ["performance.temperature." + kind + "." + item
                for kind in ("ambient", "intake", "coolant", "oil") for item in ("title", "value", "unit")]
PERFORMANCE += ["performance.pedal." + kind + "." + item
                for kind in ("throttle", "brake") for item in ("title", "value", "unit")]
PERFORMANCE += ["performance.force." + kind + "." + item
                for kind in ("longitudinal", "lateral") for item in ("title", "value", "unit")]
PERFORMANCE += ["performance." + item for item in ("battery.value", "battery.unit", "tire.title", "tire.unit",
    "tire.vehicle", "tire.badge", "steering.title", "steering.value", "steering.unit")]
PERFORMANCE += ["performance.tire." + side + "." + item
                for side in ("front_left", "front_right", "rear_left", "rear_right") for item in ("title", "value")]
SETTINGS_PAGES = ("root", "language", "theme", "theme_preview", "shift_target", "media_bar", "page_menu", "menu_position", "pedal_bar", "brake_bar", "f1_order", "ui", "f1", "menu_style", "media_notices", "wallpaper", "menu_dock", "liquid_glass", "glass_transparency", "glass_blur", "glass_highlight", "accent_palette", "media_buttons", "media_button_style", "pages", "theme_settings", "menu_shape", "overview", "overview_signals", "overview_order", "overview_migrate", "vehicle", "gauge", "gauge_signal", "gauge_style", "gauge_swap", "gauge_reset", "graph_signal", "transmission", "reduce_motion")
SETTINGS = ["settings." + page + "." + item for page in SETTINGS_PAGES for item in ("title", "back")]
SETTINGS += ["settings." + page + ".apply" for page in ("language", "theme", "shift_target", "media_bar", "page_menu", "menu_position", "pedal_bar", "brake_bar", "f1_order", "menu_style", "menu_shape", "media_notices", "media_buttons", "media_button_style", "overview_signals", "menu_dock", "glass_transparency", "glass_blur", "glass_highlight", "accent_palette", "gauge_signal", "gauge_style", "gauge_swap", "gauge_reset", "graph_signal", "transmission", "reduce_motion")]
SETTINGS += ["settings.wallpaper.default", "settings.theme.preview"]
SETTINGS += ["settings.overview_migrate.apply", "settings.overview_migrate.message", "settings.overview.message"]
SETTINGS += ["settings.theme_preview.preview_note", "settings.f1_order.hint", "settings.overview_order.hint",
             ]
SETTINGS += ["settings.ui.section." + section for section in ("theme", "menu", "media", "motion")]
SETTINGS += ["settings." + page + ".message" for page in ("language", "overview_signals", "menu_position")]
SETTINGS_ROWS = {
    "root": ("ui", "pages", "vehicle", "language", "diagnostics"),
    "ui": ("theme", "menu_position", "menu_dock", "menu_shape", "menu_style", "page_menu", "media_buttons", "media_button_style", "media_bar", "media_notices", "reduce_motion"),
    "theme_settings": ("theme", "wallpaper", "accent", "liquid_glass"),
    "pages": ("f1", "overview"), "vehicle": ("profile", "vehicle", "transmission"),
    "overview": ("signals", "order", "migrate", "reset"), "overview_migrate": ("skip",), "f1": ("pedal_bar", "brake_bar", "order", "shift_target"),
    "liquid_glass": ("transparency", "blur", "highlight"),
    "language": ("system", "korean", "english"), "menu_position": ("theme", "top", "left"),
    "menu_dock": ("theme", "on", "off"), "menu_style": ("theme", "text", "icon"),
    "menu_shape": ("buttons", "segmented"), "page_menu": ("performance", "overview", "f1", "gauges", "graphs"),
    "pedal_bar": ("continuous", "segmented"), "brake_bar": ("continuous", "segmented"),
    "media_bar": ("always", "hidden", "playing"), "media_notices": ("on", "off"),
    "reduce_motion": ("off", "on"),
    "media_buttons": ("on", "off"), "media_button_style": ("icon", "text"),
    "glass_transparency": ("reduced", "less", "standard", "more", "most"),
    "glass_blur": ("off", "low", "standard", "high", "highest"), "glass_highlight": ("soft", "standard", "strong"),
    "f1_order": ("speed_gear_rpm", "speed_rpm_gear", "gear_speed_rpm", "gear_rpm_speed", "rpm_speed_gear", "rpm_gear_speed"),
    "shift_target": tuple("rpm_" + str(rpm) for rpm in range(3000, 6701, 100)),
    "gauge": ("signal", "style", "swap", "reset"), "gauge_style": ("round", "bar", "digital"),
    "gauge_reset": ("description",), "transmission": ("dct", "manual"),
    "accent_palette": ("theme", "blue", "teal", "purple", "green", "amber", "rose", "indigo", "pink", "orange"),
    "gauge_swap": tuple("card_gauge_" + str(i) for i in range(1, 13)),
    "gauge_signal": tuple("signal_" + str(i) for i in range(36)),
    "graph_signal": tuple("signal_" + str(i) for i in range(36)),
    "overview_signals": tuple("signal_" + str(i) for i in range(36)),
    "overview_order": tuple("signal_" + str(i) for i in range(36)),
}
SETTINGS += ["settings." + page + ".row." + row + "." + item for page, rows in SETTINGS_ROWS.items() for row in rows for item in ("title", "value")]
DIAGNOSTICS = ["diagnostics.tab." + name for name in ("navigation", "carplay", "vehicle", "connectivity", "bindings")]
DIAGNOSTICS += ["diagnostics." + item for item in ("navigation.note.dipo", "navigation.note.route", "carplay.note.media", "carplay.note.hook", "carplay.import", "connectivity.wifi.button")]
DIAGNOSTICS += ["diagnostics.lighting.switch.state." + item for item in ("title", "value")]
DIAGNOSTICS += ["diagnostics.lighting.switch.mode." + mode + "." + item for mode in ("off", "parking", "low_beam", "auto") for item in ("title", "code")]
DIAGNOSTICS += ["diagnostics.lighting.receive." + item for item in ("count.title", "count.value", "separator", "age.title", "age.value")]
DIAGNOSTICS += ["diagnostics.vehicle.dct.temperature." + item for item in ("candidate", "left", "separator", "right", "unit")]
DIAGNOSTICS += ["diagnostics." + item for item in ['navigation.title', 'hud.title', 'carplay.media.title', 'carplay.link.title', 'vehicle.signals.title', 'vehicle.signals.header.signal', 'vehicle.signals.header.status', 'vehicle.signals.header.value', 'vehicle.dct.title', 'lighting.switch.title', 'lighting.sensor.title', 'lighting.lamps.title', 'lighting.mapping.title', 'bindings.vehicle.title', 'bindings.service.title', 'connectivity.wifi.title', 'connectivity.bluetooth.title', 'lighting.switch.status']]
DIAGNOSTICS += ["diagnostics." + item + "." + field for item in ['hud.installed', 'hud.service', 'hud.raw', 'hud.error', 'hud.age', 'hud.direction', 'hud.output', 'carplay.media.observer', 'carplay.media.count', 'carplay.media.age', 'carplay.media.track', 'carplay.media.artist', 'carplay.media.position', 'carplay.media.duration', 'carplay.link.library', 'carplay.link.process', 'carplay.link.hook', 'carplay.link.capture', 'connectivity.wifi.feature', 'connectivity.wifi.state', 'connectivity.wifi.observer', 'connectivity.wifi.service', 'connectivity.wifi.module', 'connectivity.wifi.network'] for field in ("title", "value")]
DIAGNOSTICS += ["diagnostics." + item + "." + field for item in ['navigation.route_observer', 'navigation.route_value', 'navigation.route_source', 'navigation.route_count', 'navigation.route_age', 'navigation.route_invalid', 'navigation.route_error', 'navigation.nav_observer', 'navigation.nav_value', 'navigation.nav_query_count', 'navigation.nav_notice_count', 'navigation.nav_age', 'navigation.nav_error', 'bindings.source.bcm', 'bindings.source.nmode', 'bindings.source.speed', 'bindings.source.pgs', 'bindings.source.hscan', 'bindings.source.media', 'bindings.service.dct', 'bindings.service.wifi', 'bindings.service.cluster', 'bindings.service.micom', 'vehicle.dct.transmission', 'vehicle.dct.temperature', 'vehicle.dct.service', 'vehicle.dct.speed', 'vehicle.dct.clutch', 'connectivity.bluetooth.controller', 'connectivity.bluetooth.patch', 'connectivity.bluetooth.status', 'connectivity.bluetooth.time', 'connectivity.bluetooth.active'] for field in ("title", "value")]
DIAGNOSTICS += ["diagnostics." + item for item in ['vehicle.dct.note', 'vehicle.signals.note', 'lighting.payload.title', 'lighting.sensor.scale', 'lighting.sensor.unmapped', 'lighting.mapping.warning', 'lighting.mapping.explanation', 'lighting.mapping.compare', 'connectivity.wifi.note', 'connectivity.bluetooth.note', 'connectivity.bluetooth.unavailable', 'connectivity.bluetooth.privacy', 'lighting.sensor.names', 'lighting.mapping.headlamps', 'lighting.mapping.switch_bits', 'lighting.payload.value', 'vehicle.pager.position', 'vehicle.pager.hint']]
DIAGNOSTICS += ["diagnostics.vehicle.signal." + signal + "." + field for signal in ['battery_voltage', 'battery_charge', 'tire_front_left', 'tire_front_right', 'tire_rear_left', 'tire_rear_right', 'oil_temperature', 'brake_pressure', 'lateral_acceleration', 'longitudinal_acceleration'] for field in ("title", "status", "value", "unit")]
DIAGNOSTICS += ["diagnostics.lighting.lamp." + lamp + "." + field for lamp in ("low_beam", "high_beam", "auto") for field in ("title", "bit", "status")]
CONNECTED = SETTINGS + DIAGNOSTICS + PERFORMANCE + SHELL_CLOCK + SHELL_MENU + SHELL_MEDIA + SHELL_NOTICE + F1 + OVERVIEW + GRAPHS + GAUGES

def overview_instances(cards):
    """Only emit identifiers implemented by the overview renderer for these cards."""
    ids = []
    for card in cards:
        if not isinstance(card, dict) or not isinstance(card.get("id"), str):
            continue
        base = "overview.instance." + card["id"]
        ids.append(base + ".title")
        ids.extend((base + ".value", base + ".unit"))
        # The user may change a card's signal after the theme is saved. These IDs
        # are all explicit renderer branches, independent of the default source.
        keys = ("single", "left", "right", "front_left", "front_right", "rear_left", "rear_right",
                "tcs", "esc", "abs", "cluster", "range")
        ids.extend(base + ".value." + key for key in keys)
        ids.extend(base + ".label." + key for key in ("left", "right", "tcs", "esc", "abs", "cluster", "range"))
        ids.append(base + ".title_unit")
        ids.extend((base + ".unit.cluster", base + ".unit.range"))
    return ids
