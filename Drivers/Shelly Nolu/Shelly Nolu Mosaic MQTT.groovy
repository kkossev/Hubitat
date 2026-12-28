/* groovylint-disable CompileStatic, DuplicateStringLiteral, LineLength, MethodCount, NglParseError, PublicMethodsBeforeNonPublicMethods, UnnecessaryGetter */
/**
 *  Shelly Nolu Mosaic MQTT - driver for Hubitat Elevation
 *
 *  Shelly Nolu Mosaic Gen4 (S4NL-0A11EUM), connected to the hub's built-in MQTT broker or to an external one.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License. You may obtain a copy of the License at:
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software distributed under the License is distributed
 *  on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License
 *  for the specific language governing permissions and limitations under the License.
 *
 *  Shelly API: https://shelly-api-docs.shelly.cloud/gen2/ComponentsAndServices/LedStrip
 *              https://shelly-api-docs.shelly.cloud/gen2/ComponentsAndServices/Mqtt/
 *
 * ver. 1.0.0  2026-12-28 kkossev, Claude  - first version
 */

static String version() { '1.0.0' }
static String timeStamp() { '2026/12/28 6:55 PM' }

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field

@Field static final Boolean DEFAULT_DEBUG_LOGGING = false

metadata {
    definition(name: 'Shelly Nolu Mosaic MQTT', namespace: 'kkossev', author: 'Krassimir Kossev', importUrl: 'https://raw.githubusercontent.com/kkossev/Hubitat/development/Drivers/Shelly%20Nolu/Shelly%20Nolu%20Mosaic%20MQTT.groovy', singleThreaded: true) {
        capability 'Actuator'
        capability 'Light'
        capability 'Switch'
        capability 'SwitchLevel'
        capability 'ColorControl'
        capability 'ColorTemperature'
        capability 'ColorMode'
        capability 'LightEffects'
        capability 'Initialize'
        capability 'Refresh'
        capability 'HealthCheck'

        attribute 'healthStatus', 'enum', ['unknown', 'offline', 'online']
        attribute 'rtt', 'number'
        attribute 'effectSpeed', 'number'
        attribute 'effectIntensity', 'number'
        attribute 'palette', 'string'

        command 'setEffectByName', [
            [name: 'Effect*', type: 'ENUM', constraints: EFFECTS.values()*.name, description: 'Effect to start'],
            [name: 'Speed', type: 'NUMBER', description: '0..100, optional'],
            [name: 'Intensity', type: 'NUMBER', description: '0..100, optional'],
            [name: 'Palette', type: 'ENUM', constraints: PALETTES, description: 'Optional']
        ]
        command 'setEffectColors', [
            [name: 'Primary color', type: 'STRING', description: 'Hex color, e.g. #FF8000'],
            [name: 'Background color', type: 'STRING', description: 'Hex color, e.g. #000040, optional']
        ]
        command 'setMusic', [
            [name: 'Gain', type: 'NUMBER', description: 'Microphone gain 0..100, optional'],
            [name: 'Automatic gain', type: 'ENUM', constraints: ['on', 'off'], description: 'Optional']
        ]
    }

    preferences {
        input name: 'topicPrefix', type: 'text', title: '<b>MQTT topic prefix</b>', description: 'As shown in the MQTT settings of the Mosaic, e.g. shellynolumosaic-aabbccddeeff', required: true
        input name: 'brokerType', type: 'enum', title: '<b>MQTT broker</b>', options: ['builtin': 'Built-in broker of this hub', 'external': 'External broker'], defaultValue: 'builtin', required: true
        if (settings?.brokerType == 'external') {
            input name: 'brokerHost', type: 'text', title: '<b>External broker address</b>', required: true
            input name: 'brokerPort', type: 'number', title: '<b>External broker port</b>', defaultValue: 1883, required: true
            input name: 'brokerUser', type: 'text', title: '<b>External broker user name</b>', required: false
            input name: 'brokerPassword', type: 'password', title: '<b>External broker password</b>', required: false
        }
        input name: 'txtEnable', type: 'bool', title: '<b>Enable descriptionText logging</b>', defaultValue: true
        input name: 'logEnable', type: 'bool', title: '<b>Enable debug logging</b>', description: 'Turns off automatically after 24 hours', defaultValue: DEFAULT_DEBUG_LOGGING
    }
}

// The numbers are Shelly's own effect ids. Do not renumber: they are used in rules.
// controls: the LedStrip.Set parameters which the effect accepts, as reported by LedStrip.ListAllEffects
@Field static final Map<String, Map> EFFECTS = [
    solid         : [id: 0,    name: 'Solid Color',      controls: ['rgb']],
    blink         : [id: 1,    name: 'Blink',            controls: ['rgb', 'bg_rgb', 'speed', 'intensity']],
    fade          : [id: 2,    name: 'Fade',             controls: ['rgb', 'speed']],
    rainbow       : [id: 3,    name: 'Rainbow',          controls: ['speed', 'reverse']],
    colorwipe     : [id: 4,    name: 'Color Wipe',       controls: ['rgb', 'speed', 'reverse']],
    aurora        : [id: 5,    name: 'Aurora',           controls: ['bg_rgb', 'palette', 'intensity', 'speed']],
    twinkle       : [id: 6,    name: 'Twinkle',          controls: ['bg_rgb', 'palette', 'intensity', 'speed']],
    glitterwaves  : [id: 7,    name: 'Glitter Waves',    controls: ['rgb', 'bg_rgb', 'intensity', 'speed', 'reverse']],
    meteors       : [id: 8,    name: 'Meteors',          controls: ['bg_rgb', 'palette', 'intensity', 'speed']],
    snow          : [id: 9,    name: 'Snow',             controls: ['rgb', 'bg_rgb', 'intensity', 'speed', 'reverse']],
    lightning     : [id: 10,   name: 'Lightning',        controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    split         : [id: 11,   name: 'Split',            controls: ['rgb', 'bg_rgb', 'intensity', 'reverse']],
    gradient      : [id: 12,   name: 'Gradient',         controls: ['rgb', 'bg_rgb', 'reverse']],
    palettestatic : [id: 13,   name: 'Static Palette',   controls: ['rgb', 'palette', 'reverse']],
    glow          : [id: 14,   name: 'Glow',             controls: ['rgb', 'bg_rgb', 'speed']],
    marquee       : [id: 15,   name: 'Marquee',          controls: ['rgb', 'bg_rgb', 'intensity', 'speed', 'reverse']],
    flow          : [id: 16,   name: 'Color Flow',       controls: ['rgb', 'bg_rgb', 'intensity', 'speed', 'reverse']],
    sweep         : [id: 17,   name: 'Sweep',            controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    pendulum      : [id: 18,   name: 'Pendulum',         controls: ['palette', 'intensity', 'speed']],
    orbit         : [id: 19,   name: 'Orbit',            controls: ['palette', 'intensity', 'speed']],
    bounce        : [id: 20,   name: 'Bounce',           controls: ['bg_rgb', 'palette', 'intensity', 'speed']],
    flames        : [id: 21,   name: 'Flames',           controls: ['palette', 'intensity', 'speed', 'reverse']],
    candlelight   : [id: 22,   name: 'Candlelight',      controls: ['rgb', 'intensity', 'speed']],
    starlight     : [id: 23,   name: 'Starlight',        controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    scatter       : [id: 24,   name: 'Scatter',          controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    bursts        : [id: 25,   name: 'Bursts',           controls: ['palette', 'intensity', 'speed']],
    pulse         : [id: 26,   name: 'Pulse',            controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    prism         : [id: 27,   name: 'Prism',            controls: ['speed', 'reverse']],
    drift         : [id: 28,   name: 'Color Drift',      controls: ['rgb', 'palette', 'intensity', 'speed', 'reverse']],
    warm          : [id: 29,   name: 'Warm White',       controls: [], kelvin: 2700],
    neutral       : [id: 30,   name: 'Neutral White',    controls: [], kelvin: 4600],
    cold          : [id: 31,   name: 'Cold White',       controls: [], kelvin: 6500],
    // effects which react to sound
    blurz         : [id: 1000, name: 'BlurZ',            controls: ['palette', 'intensity', 'speed']],
    freqwave      : [id: 1001, name: 'FreqWave',         controls: ['intensity', 'speed']],
    pixeldance    : [id: 1002, name: 'Pixel Dance',      controls: ['bg_rgb', 'palette', 'intensity', 'speed']],
    levelbar      : [id: 1003, name: 'Level Bar',        controls: ['palette', 'intensity', 'speed']],
    centerlevel   : [id: 1004, name: 'Center Level',     controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    centerspectrum: [id: 1005, name: 'Center Spectrum',  controls: ['palette', 'intensity', 'speed']],
    dancingdots   : [id: 1006, name: 'Dancing Dots',     controls: ['palette', 'intensity', 'speed']],
    splashes      : [id: 1007, name: 'Splashes',         controls: ['palette', 'intensity', 'speed']],
    beatsplash    : [id: 1008, name: 'Beat Splash',      controls: ['palette', 'intensity', 'speed']],
    soundcolor    : [id: 1009, name: 'Sound Color',      controls: ['intensity', 'speed']],
    ripple        : [id: 1010, name: 'Ripple',           controls: ['palette', 'intensity', 'speed']],
    tonesparks    : [id: 1011, name: 'Tone Sparks',      controls: ['palette', 'intensity', 'speed']],
    lava          : [id: 1012, name: 'Lava',             controls: ['palette', 'intensity', 'speed']],
    audiosolid    : [id: 1013, name: 'Audio Solid',      controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    audiomono     : [id: 1014, name: 'Audio Mono',       controls: ['rgb', 'palette', 'intensity', 'speed']],
    audiosplit    : [id: 1015, name: 'Audio Split',      controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    beatflash     : [id: 1016, name: 'Beat Flash',       controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    beatcolor     : [id: 1017, name: 'Beat Color',       controls: ['palette', 'intensity', 'speed']],
    beatburst     : [id: 1018, name: 'Beat Burst',       controls: ['palette', 'intensity', 'speed']],
    beatsparkle   : [id: 1019, name: 'Beat Sparkle',     controls: ['rgb', 'bg_rgb', 'intensity', 'speed']],
    beatshift     : [id: 1020, name: 'Beat Shift',       controls: ['palette', 'intensity', 'speed', 'reverse']],
    audiosplitgrow: [id: 1021, name: 'Audio Split Grow', controls: ['rgb', 'bg_rgb', 'intensity', 'speed']]
]
@Field static final List<String> PALETTES = ['rainbow', 'pastel', 'fire', 'forest', 'ocean', 'monochrome', 'harmony', 'contrast', 'complementary']

// JSON-RPC request ids. The Mosaic returns the id in its reply.
@Field static final Integer RPC_SET = 1
@Field static final Integer RPC_GET_STATUS = 2
@Field static final Integer RPC_GET_CONFIG = 3
@Field static final Integer RPC_PING = 4

@Field static final Integer COMMAND_TIMEOUT = 10        // seconds to wait for a reply from the Mosaic
@Field static final Integer DIGITAL_TIMER = 3000        // ms after a command in which the changes are marked as 'digital'
@Field static final Integer RECONNECT_BASE_DELAY = 5    // seconds
@Field static final Integer RECONNECT_MAX_DELAY = 300   // seconds

// ---------------------------- lifecycle ----------------------------

void installed() {
    logInfo 'installed'
    sendEvent(name: 'healthStatus', value: 'unknown')
    // initialize() runs after the topic prefix is saved in the preferences
}

void updated() {
    logInfo "updated, driver version ${version()} ${timeStamp()}"
    initialize()
    if (settings?.logEnable) { runIn(86400, 'logsOff') }
}

// called by the hub also after a restart
void initialize() {
    unschedule('mqttReconnect')
    unschedule('checkConnection')
    unschedule('replyTimeout')
    unschedule('healthCheck')
    state.driverVersion = "${version()} ${timeStamp()}".toString()
    state.reconnectAttempts = 0
    String effectsJson = JsonOutput.toJson(EFFECTS.collectEntries { key, effect -> [(effect.id.toString()): effect.name] })
    if (device.currentValue('lightEffects') != effectsJson) { sendEvent(name: 'lightEffects', value: effectsJson) }
    runEvery1Hour('healthCheck')
    connect()
}

void uninstalled() {
    unschedule()
    disconnect()
}

void logsOff() {
    logInfo 'debug logging disabled'
    device.updateSetting('logEnable', [value: 'false', type: 'bool'])
}

// ---------------------------- MQTT connection ----------------------------

private String getPrefix() { return settings?.topicPrefix?.trim() }
private String getClientId() { return "hubitat-nolu-${device.id}".toString() }      // the replies are sent to <clientId>/rpc

private void connect() {
    if (!getPrefix()) {
        log.warn "${device.displayName} enter the MQTT topic prefix of the Mosaic in the preferences"
        return
    }
    disconnect()
    try {
        if (settings?.brokerType == 'external') {
            if (!settings?.brokerHost) {
                log.warn "${device.displayName} enter the address of the external broker in the preferences"
                return
            }
            interfaces.mqtt.connect("tcp://${settings.brokerHost.trim()}:${settings.brokerPort ?: 1883}".toString(), getClientId(), settings.brokerUser, settings.brokerPassword)
        }
        else {
            interfaces.mqtt.connectToBuiltInBroker(getClientId())
        }
        logDebug "connecting to the ${settings?.brokerType ?: 'builtin'} broker as ${getClientId()}"
        runIn(5, 'checkConnection')
    } catch (Exception e) {
        logError "MQTT connection failed: ${e.message}"
        scheduleReconnect()
    }
}

private void disconnect() {
    try {
        interfaces.mqtt.disconnect()
    } catch (Exception e) {
        logDebug "disconnect: ${e.message}"
    }
}

// called by the platform when the status of the MQTT connection changes. It can run before connect() has finished.
void mqttClientStatus(String status) {
    logDebug "mqttClientStatus: ${status}"
    if (status?.toLowerCase()?.contains('succeeded')) {
        subscribeTopics()
    }
    else if (status?.toLowerCase()?.startsWith('error')) {
        logError "MQTT ${status}"
        sendHealthStatus('offline')
        scheduleReconnect()
    }
}

void checkConnection() {
    if (!interfaces.mqtt.isConnected()) { scheduleReconnect() }
}

private void subscribeTopics() {
    ["${getClientId()}/rpc", "${getPrefix()}/online", "${getPrefix()}/status/ledstrip:0"].each { topic ->
        interfaces.mqtt.subscribe(topic.toString())
        logDebug "subscribed to ${topic}"
    }
    state.reconnectAttempts = 0
    unschedule('mqttReconnect')
    logInfo 'connected to the MQTT broker'
    refresh()
}

private void scheduleReconnect() {
    Integer attempts = (state.reconnectAttempts ?: 0) as Integer
    Integer delay = Math.min(RECONNECT_MAX_DELAY, RECONNECT_BASE_DELAY * (1 << Math.min(attempts, 6)))
    state.reconnectAttempts = attempts + 1
    logDebug "reconnecting in ${delay} seconds"
    runIn(delay, 'mqttReconnect')
}

void mqttReconnect() {
    if (interfaces.mqtt.isConnected()) { return }
    connect()
}

void healthCheck() {
    if (!getPrefix()) { return }
    if (interfaces.mqtt.isConnected()) {
        sendRpc(RPC_GET_STATUS, 'LedStrip.GetStatus')
    }
    else {
        sendHealthStatus('offline')
        connect()
    }
}

// ---------------------------- messages to the Mosaic ----------------------------

private void sendRpc(Integer id, String method, Map params = [:]) {
    if (!getPrefix() || !interfaces.mqtt.isConnected()) {
        log.warn "${device.displayName} ${method} was not sent: not connected to the MQTT broker"
        return
    }
    String payload = JsonOutput.toJson([id: id, src: getClientId(), method: method, params: [id: 0] + params])
    logDebug "sending ${payload}"
    interfaces.mqtt.publish("${getPrefix()}/rpc".toString(), payload)
    runIn(COMMAND_TIMEOUT, 'replyTimeout')
}

private void setStrip(Map params) {
    state.lastCommand = now()
    sendRpc(RPC_SET, 'LedStrip.Set', params)
}

void replyTimeout() {
    log.warn "${device.displayName} no reply from the Mosaic. Check that it is connected to the same MQTT broker and that the topic prefix is correct"
    state.pingTime = null
    sendHealthStatus('offline')
}

// ---------------------------- messages from the Mosaic ----------------------------

void parse(String description) {
    Map message = interfaces.mqtt.parseMessage(description)
    String topic = message?.topic
    String payload = message?.payload
    logDebug "received ${topic} : ${payload}"
    if (topic == "${getPrefix()}/online".toString()) {
        if (payload == 'true') {
            Boolean wasOnline = device.currentValue('healthStatus') == 'online'
            sendHealthStatus('online')
            if (!wasOnline) { refresh() }     // the status and the favorite effects may have changed
        }
        else if (payload == 'false') {
            sendHealthStatus('offline')
        }
        return
    }
    def json
    try {
        json = new JsonSlurper().parseText(payload)
    } catch (Exception e) {
        logDebug "ignored a message which is not JSON: ${e.message}"
        return
    }
    if (!(json instanceof Map)) { return }
    if (topic == "${getClientId()}/rpc".toString()) {
        parseReply(json)
    }
    else if (topic == "${getPrefix()}/status/ledstrip:0".toString()) {
        // may be a retained message, so it does not prove that the Mosaic is online
        parseStatus(json)
    }
}

private void parseReply(Map reply) {
    unschedule('replyTimeout')
    sendHealthStatus('online')
    if (reply.error) {
        logError "the Mosaic rejected the command: ${reply.error.message} (code ${reply.error.code})"
        return
    }
    switch (reply.id) {
        case RPC_PING:
            if (state.pingTime) {
                Long rtt = now() - (state.pingTime as Long)
                state.pingTime = null
                sendEvent(name: 'rtt', value: rtt, unit: 'ms', type: 'digital')
                logInfo "rtt is ${rtt} ms"
            }
            parseStatus(reply.result ?: [:])
            break
        case RPC_GET_STATUS:
            parseStatus(reply.result ?: [:])
            break
        case RPC_GET_CONFIG:
            if (reply.result?.effects instanceof List) { state.favorites = reply.result.effects }
            break
    }
}

// A missing field means that the running effect does not use it
private void parseStatus(Map status) {
    if (status.on != null) { sendChange('switch', status.on ? 'on' : 'off') }
    if (status.brightness != null) { sendChange('level', status.brightness as Integer, '%') }
    if (status.effect != null) { parseEffect(status.effect.toString()) }
    if (status.speed != null) { sendChange('effectSpeed', status.speed as Integer, '%') }
    if (status.intensity != null) { sendChange('effectIntensity', status.intensity as Integer, '%') }
    if (status.palette != null) { sendChange('palette', status.palette.toString()) }
    if (status.rgb instanceof List && status.rgb.size() == 3 && !EFFECTS[state.effect]?.kelvin) { parseColor(status.rgb) }
}

private void parseEffect(String key) {
    state.effect = key
    Map effect = EFFECTS[key]
    sendChange('effectName', effect?.name ?: key)
    if (effect?.kelvin) {
        sendChange('colorMode', 'CT')
        sendChange('colorTemperature', effect.kelvin, '°K')
        sendChange('colorName', effect.name)
    }
    else {
        sendChange('colorMode', key == 'solid' ? 'RGB' : 'EFFECTS')
    }
    if (effect) {
        // clear what was left from the previous effect
        [speed: 'effectSpeed', intensity: 'effectIntensity', palette: 'palette'].each { control, attributeName ->
            if (!(control in effect.controls) && device.currentValue(attributeName) != null) { device.deleteCurrentState(attributeName) }
        }
    }
}

private void parseColor(List rgb) {
    List<Integer> color = rgb.collect { it as Integer }
    List hsv = hubitat.helper.ColorUtils.rgbToHSV(color)
    Integer hue = Math.round(hsv[0] as Float) as Integer
    Integer saturation = Math.round(hsv[1] as Float) as Integer
    sendChange('hue', hue, '%')
    sendChange('saturation', saturation, '%')
    sendChange('color', hubitat.helper.ColorUtils.rgbToHEX(color))
    sendChange('colorName', convertHueToGenericColorName(hue, saturation))
}

private void sendChange(String name, Object value, String unit = null) {
    if (device.currentValue(name)?.toString() == value?.toString()) { return }
    String type = now() - ((state.lastCommand ?: 0) as Long) < DIGITAL_TIMER ? 'digital' : 'physical'
    String text = "${name} is ${value}${unit ?: ''} [${type}]".toString()
    sendEvent(name: name, value: value, unit: unit, type: type, descriptionText: "${device.displayName} ${text}".toString())
    logInfo text
}

private void sendHealthStatus(String value) {
    if (device.currentValue('healthStatus') == value) { return }
    sendEvent(name: 'healthStatus', value: value, type: 'digital', descriptionText: "${device.displayName} healthStatus is ${value}".toString())
    if (value == 'online') { logInfo 'is online' } else { log.warn "${device.displayName} is ${value}" }
}

// ---------------------------- commands ----------------------------

void on() { setStrip([on: true]) }

void off() { setStrip([on: false]) }

void setLevel(level, duration = null) {
    Integer brightness = percent(level)
    if (brightness == 0) {
        off()
        return
    }
    Map params = [on: true, brightness: brightness]
    if (duration != null) { params.transition_duration = duration as BigDecimal }
    setStrip(params)
}

// The solid effect is selected, because many effects ignore the color
void setColor(Map color) {
    if (color?.hue == null || color?.saturation == null) {
        log.warn "${device.displayName} setColor needs hue and saturation: ${color}"
        return
    }
    if (color.level != null && percent(color.level) == 0) {
        off()
        return
    }
    List rgb = hubitat.helper.ColorUtils.hsvToRGB([percent(color.hue), percent(color.saturation), 100])
    Map params = [on: true, effect: 'solid', rgb: rgb.collect { it as Integer }]
    if (color.level != null) { params.brightness = percent(color.level) }
    setStrip(params)
}

void setHue(hue) {
    setColor([hue: hue, saturation: device.currentValue('saturation') ?: 100])
}

void setSaturation(saturation) {
    setColor([hue: device.currentValue('hue') ?: 0, saturation: saturation])
}

// The Mosaic has only three whites, the nearest one is used
void setColorTemperature(kelvin, level = null, duration = null) {
    if (level != null && percent(level) == 0) {
        off()
        return
    }
    String key = EFFECTS.findAll { it.value.kelvin }.min { Math.abs(it.value.kelvin - (kelvin as Integer)) }.key
    Map params = [on: true, effect: key]
    if (level != null) { params.brightness = percent(level) }
    if (duration != null) { params.transition_duration = duration as BigDecimal }
    setStrip(params)
}

void setEffect(effectNumber) {
    String key = EFFECTS.find { it.value.id == (effectNumber as Integer) }?.key
    if (key == null) {
        log.warn "${device.displayName} there is no effect number ${effectNumber}"
        return
    }
    startEffect(key)
}

void setNextEffect() { stepEffect(1) }

void setPreviousEffect() { stepEffect(-1) }

void setEffectByName(String name, speed = null, intensity = null, String palette = null) {
    String key = EFFECTS.find { it.key.equalsIgnoreCase(name) || it.value.name.equalsIgnoreCase(name) }?.key
    if (key == null) {
        log.warn "${device.displayName} there is no effect '${name}'"
        return
    }
    if (palette && !(palette in PALETTES)) {
        log.warn "${device.displayName} there is no palette '${palette}'"
        return
    }
    Map options = [:]
    if (speed != null) { options.speed = percent(speed) }
    if (intensity != null) { options.intensity = percent(intensity) }
    if (palette) { options.palette = palette }
    startEffect(key, options)
}

// Changes the colors of the running effect
void setEffectColors(String primary, String background = null) {
    Map colors = [:]
    if (primary) { colors.rgb = hexToRgb(primary) }
    if (background) { colors.bg_rgb = hexToRgb(background) }
    if (!colors || colors.containsValue(null)) {
        log.warn "${device.displayName} setEffectColors needs hex colors such as #FF8000"
        return
    }
    Map params = acceptedOptions(state.effect, colors)
    if (params) { setStrip(params) } else { log.warn "${device.displayName} the effect ${device.currentValue('effectName')} does not use these colors" }
}

void setMusic(gain, String autoGain = null) {
    Map params = [:]
    if (gain != null) { params.audio_gain = percent(gain) }
    if (autoGain) { params.audio_norm = autoGain == 'on' }
    if (params) { setStrip(params) }
}

void refresh() {
    sendRpc(RPC_GET_CONFIG, 'LedStrip.GetConfig')
    sendRpc(RPC_GET_STATUS, 'LedStrip.GetStatus')
}

void ping() {
    state.pingTime = now()
    sendRpc(RPC_PING, 'LedStrip.GetStatus')
}

// ---------------------------- helpers ----------------------------

private void startEffect(String key, Map options = [:]) {
    setStrip([on: true, effect: key] + acceptedOptions(key, options))
}

// Steps through the favorite effects, which are selected in the Shelly app or web page
private void stepEffect(Integer step) {
    List<String> favorites = (state.favorites ?: []).findAll { EFFECTS.containsKey(it) }
    if (!favorites) { favorites = EFFECTS.keySet() as List<String> }
    Integer index = favorites.indexOf(state.effect)
    if (index < 0) { index = step > 0 ? -1 : 0 }
    startEffect(favorites[(index + step + favorites.size()) % favorites.size()])
}

private Map acceptedOptions(String key, Map options) {
    Map effect = EFFECTS[key]
    if (effect == null) { return options }
    Map accepted = options.findAll { it.key in effect.controls }
    if (accepted.size() < options.size()) { logDebug "${effect.name} does not use ${(options.keySet() - accepted.keySet()).join(', ')}" }
    return accepted
}

private Integer percent(Object value) {
    return Math.max(0, Math.min(100, Math.round(value as Float) as Integer))
}

private List<Integer> hexToRgb(String hex) {
    String digits = hex.trim().replace('#', '')
    if (!(digits ==~ /[0-9a-fA-F]{6}/)) { return null }
    return [0, 2, 4].collect { Integer.parseInt(digits.substring(it, it + 2), 16) }
}

private void logDebug(String message) { if (settings?.logEnable) { log.debug "${device.displayName} ${message}" } }
private void logInfo(String message) { if (settings?.txtEnable != false) { log.info "${device.displayName} ${message}" } }
private void logError(String message) { log.error "${device.displayName} ${message}" }
