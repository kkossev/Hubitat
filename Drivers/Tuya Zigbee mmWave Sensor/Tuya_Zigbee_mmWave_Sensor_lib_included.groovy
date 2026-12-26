/* groovylint-disable NglParseError, ImplicitReturnStatement, InsecureRandom, MethodReturnTypeRequired, MethodSize, ParameterName, PublicMethodsBeforeNonPublicMethods, StaticMethodsBeforeInstanceMethods, UnnecessaryGroovyImport, UnnecessaryObjectReferences, UnusedImport, VariableName */ 
 /*
 *  Tuya Zigbee mmWave Sensor - driver for Hubitat Elevation
 *
 *  https://community.hubitat.com/t/w-i-p-tuya-zigbee-mmwave-sensors/137410/1
 *
 * 	Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except
 * 	in compliance with the License. You may obtain a copy of the License at:
 *
 * 		http://www.apache.org/licenses/LICENSE-2.0
 *
 * 	Unless required by applicable law or agreed to in writing, software distributed under the License is distributed
 * 	on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License
 * 	for the specific language governing permissions and limitations under the License.
 *
 * Credits: Hubitat and Zigbee2MQTT communities, Jonathan Bradshaw, w35l3y and many others.
 *
 * ver. 3.0.6  2024-04-06 kkossev  - first version (derived from Tuya 4 In 1 driver)
 * ..............................
 * ver. 4.0.0  2025-09-04 kkossev  - deviceProfileV4 BRANCH created
 * ver. 4.0.1  2025-09-14 kkossev  - (deviceProfileV4 dev. branch) added new debug commands; added debug info in states gitHubV4 and profilesV4; added g_loadProfilesCooldown logic - prevent multiple profile loading attempts after JSON parsing errors within short time
 * ver. 4.0.2  2025-09-17 kkossev  - (deviceProfileV4 dev. branch) added HOBEIAN ZG-204ZV and TS0601 _TZE200_uli8wasj _TZE200_grgol3xp _TZE200_rhgsbacq _TZE200_y8jijhba into TS0601_HOBEIAN_RADAR profile; profilesV4 code moved to the library; temperature and humidity as custom attributes; 
 *                                   changed the default offlineCheck for mmWave sensors to 60 minutes; LoadAllDefaults reloades the profilesV4 cache from Hubitat storage;
 *                                   moved TS0601 _TZE284_iadro9bf _TZE204_iadro9bf _TZE204_qasjif9e _TZE204_ztqnh5cg into a new TS0601_TUYA_RADAR_2 profile
 * ver. 4.0.3  2025-09-19 kkossev  - (deviceProfileV4 dev. branch) cooldwown timer is started on JSON local storage read or parsing error; importUrl updated; added _TZE204_muvkrjr5 into TS0601_TUYA_RADAR_2 profile; 
 *                                   automatically load the standard JSON file from GitHub on driver installation if not present locally (one time action after installation or hub reboot)
 * ver. 4.1.0  2025-10-11 kkossev  - changed the default URLs to the development branch; added 'Update From Local Storage' command, show the JSON version and timestamp in the sendInfoEvent; 
 * ver. 4.2.0  2025-10-12 kkossev  - added 'Load User Custom Profiles From Local Storage' command and functionality (per device); show the currently loaded profile filename in the deviceProfileFile attribute;
 * ver. 4.2.1  2025-10-19 kkossev  - added attributes 'switch', 'switchOnTime', 'switchState' for NEO NAS-PS10B2; added 'blockTime', 'motionDetectionDelayTime', 'radarScene', 'sensorMode', 'distanceReportMode' for TS0225_LEAPMMW_RADAR Z2M compatibility
 * ver. 4.2.2  2026-06-27 kkossev  - added HOBEIAN ZG-204ZK 24 GHz Human Presence Detector (TS0601 _TZE200_ka8l86iu)
 * ver. 4.2.3  2026-06-28 kkossev  - added ignoreSSLIssues=true for HTTPS profile JSON downloads;
 * ver. 4.2.4  2026-07-09 kkossev  - mutiple bug fixes
 * ver. 4.2.5  2026-08-30 kkossev  - аdded support for SONOFF SNZB-06P24 Presence Sensor
 * ver. 4.2.6  2026-12-26 kkossev  - (dev. branch) added iHseno battery presence sensor (_TZE284_debczeci); fixed manual Device Profile switching
 *
 *                                   TODO: new info page on WiKi
 *                                   TODO: Show both the profile key and the profile name in the Preferences page!
 *                                   TODO: handle the Unprocessed ZDO command: cluster=8032 after hub reboot
 *                                   TODO: go to the bottom of the reason for : loadProfilesFromJSON exception: error converting JSON: Unable to determine the current character, it is not a string, number, array, or object
 *                                   TODO: do not load profiles when metadata is not available (device just paired)
 *                                   TODO: 
*/

static String version() { "4.2.6" }
static String timeStamp() {"2026/12/26 11:05 PM"}

@Field static final Boolean _DEBUG = false           // debug commands
@Field static final Boolean _TRACE_ALL = false      // trace all messages, including the spammy ones
@Field static final Boolean DEFAULT_DEBUG_LOGGING = true 

@Field static final String DEFAULT_PROFILES_FILENAME = "deviceProfilesV4_mmWave.json"
@Field static String defaultGitHubURL = 'https://raw.githubusercontent.com/kkossev/Hubitat/development/Drivers/Tuya%20Zigbee%20mmWave%20Sensor/deviceProfilesV4_mmWave.json'

import groovy.transform.Field
import hubitat.device.HubMultiAction
import hubitat.device.Protocol
import hubitat.helper.HexUtils
import hubitat.zigbee.zcl.DataType
import java.util.concurrent.ConcurrentHashMap
import groovy.json.JsonSlurper
import groovy.json.JsonOutput







deviceType = "mmWaveSensor"
@Field static final String DEVICE_TYPE = "mmWaveSensor"

metadata {
    definition (
        name: 'Tuya Zigbee mmWave Sensor',
        importUrl: 'https://raw.githubusercontent.com/kkossev/Hubitat/refs/heads/development/Drivers/Tuya%20Zigbee%20mmWave%20Sensor/Tuya_Zigbee_mmWave_Sensor_lib_included.groovy',
        namespace: 'kkossev', author: 'Krassimir Kossev', singleThreaded: true )
    {

        capability 'MotionSensor'
        capability 'IlluminanceMeasurement'
        capability 'Configuration'
        capability 'Refresh'
        capability 'Health Check'
        
        attribute 'absenceTime', 'number'                       // BlackSquareRadar only
        attribute 'batteryVoltage', 'number'
        attribute 'antiInterference', 'enum', ['0 - OFF', '1 - ON']
        attribute 'detectionDelay', 'decimal'
        attribute 'deviceProfileFile', 'string'                 // shows the currently loaded profile filename
        attribute 'distance', 'number'                          // Tuya Radar
        attribute 'distanceReporting', 'enum', ['disabled', 'enabled']
        attribute 'fadingTime', 'decimal'
        attribute 'healthStatus', 'enum', ['offline', 'online']
        attribute 'humanMotionState', 'enum', ['none', 'moving', 'small', 'stationary', 'static', 'present', 'peaceful', 'large']
        attribute 'humidity', 'number'                          // TS0601_HOBEIAN_RADAR
        attribute 'illumState', 'enum', ['dark', 'light', 'unknown']
        attribute 'keepTime', 'enum', ['10 seconds', '30 seconds', '60 seconds', '120 seconds']
        attribute 'ledIndicator', 'number'
        attribute 'maximumDistance', 'decimal'
        attribute 'minimumDistance', 'decimal'
        attribute 'motionDetectionDistance', 'decimal'          // entry_distance //changed 05/11/2024 - was 'number'
        attribute 'motionDetectionMode', 'enum', ['0 - onlyPIR', '1 - PIRandRadar', '2 - onlyRadar']    // added 07/24/2024
        attribute 'motionDetectionSensitivity', 'number'        // entry_sensitivity
        attribute 'motionDetectionDelayTime', 'decimal'         // entry_filter_time
        attribute 'occupiedTime', 'number'                      // BlackSquareRadar & LINPTECH // was existance_time
        attribute 'radarAlarmMode', 'enum',   ['0 - arm', '1 - off', '2 - alarm', '3 - doorbell']
        attribute 'radarAlarmVolume', 'enum', ['0 - low', '1 - medium', '2 - high', '3 - mute']
        attribute 'blockTime', 'decimal'
        attribute 'radarSensitivity', 'number'
        attribute 'radarScene', 'enum', ['custom', 'toilet', 'kitchen', 'hallway', 'bedroom', 'livingroom', 'meetingroom', 'default']
        attribute 'radarStatus', 'enum', ['checking', 'check_success', 'check_failure', 'others', 'comm_fault', 'radar_fault']
        attribute 'sensorMode', 'enum', ['normal', 'occupied', 'unoccupied']
        attribute 'smallMotionDetectionSensitivity', 'number'   // added 04/25/2024
        attribute 'spatialLearningState', 'enum', ['idle', 'learning', 'success', 'failed', 'timeout']  // SONOFF SNZB-06P24
        attribute 'staticDetectionDistance', 'decimal'          // added 05/1/2024
        attribute 'staticDetectionSensitivity', 'number'        // added 10/29/2023
        attribute 'switch', 'enum', ['manual', 'auto']          // NEO NAS-PS10B2
        attribute 'switchOnTime', 'number'                      // NEO NAS-PS10B2
        attribute 'switchState', 'enum', ['OFF', 'ON']          // NEO NAS-PS10B2
        attribute 'tamper', 'enum', ['clear', 'detected']
        attribute 'distanceReportMode', 'enum', ['normal', 'occupancy detection']
        attribute 'temperature', 'number'                       // TS0601_HOBEIAN_RADAR
        attribute 'unacknowledgedTime', 'number'                // AIR models
        attribute 'WARNING', 'string'
        attribute 'zoneEnable', 'number'                        // SONOFF SNZB-06P24 - raw zone enable bitmap (0xFC11:0x2016)
        attribute 'zonesEnabled', 'string'                      // SONOFF SNZB-06P24 - human readable list of the enabled detection zones
        attribute 'zonesOccupied', 'string'                     // SONOFF SNZB-06P24 - human readable list of the currently occupied zones (experimental)
        attribute 'zoneStatus', 'number'                        // SONOFF SNZB-06P24 - raw zone occupancy bitmap (0xFC11:0x2015, experimental)

        command 'sendCommand', [
            [name:'command', type: 'STRING', description: '⚡ Send a device-specific command with optional parameter value • Click the Run button to see the list of available commands', constraints: ['STRING']],
            [name:'val',     type: 'STRING', description: 'command parameter value', constraints: ['STRING']]
        ]
        command 'setPar', [
                [name:'par', type: 'STRING', description: '⚙️ Update a device preference parameter and send it to the device • Click the Run button to see the list of available parameters', constraints: ['STRING']],
                [name:'val', type: 'STRING', description: 'preference parameter value', constraints: ['STRING']]
        ]
        command 'loadStandardProfilesFromGitHub', [[name: '📥 Download and load STANDARD device profiles from GitHub<br>• Downloads latest official profiles<br>• Overwrites local file: deviceProfilesV4.json<br>• Clears any custom profiles for this device<br>• This choice persists after hub reboot']]
        command 'loadStandardProfilesFromLocalStorage', [[name: '📂 Load STANDARD device profiles from local storage<br>• Reloads from: deviceProfilesV4.json<br>• Clears any custom profiles for this device<br>• Use after manual edits to local standard JSON file<br>• This choice persists after hub reboot']]
        command 'loadUserCustomProfilesFromLocalStorage', [[name: 'filename', type: 'STRING', description: '📝 Custom JSON filename (e.g., deviceProfilesV4_custom.json)<br>• Loads CUSTOM device profiles from local storage<br>• This choice persists after hub reboot', constraints: ['STRING']]]
        if (_DEBUG) {
            command 'test', [[name: "test", type: "STRING", description: "test", defaultValue : ""]] 
            // testParse is defined in the common library
            // tuyaTest is defined in the common library
            command 'cacheTest', [[name: "action", type: "ENUM", description: "Cache action", constraints: ["Info", "Initialize", "currentProfilesV4 Dump", "Clear"], defaultValue: "Info"]]
        }
        
        // Generate fingerprints from optimized g_deviceFingerprintsV4 map (fast access!)
        // Uses pre-loaded fingerprint data instead of processing g_deviceProfilesV4
        if (g_deviceFingerprintsV4 && !g_deviceFingerprintsV4.isEmpty()) {
            g_deviceFingerprintsV4.each { profileName, fingerprintData ->
                fingerprintData.fingerprints?.each { fingerprintMap ->
                    fingerprint fingerprintMap
                }
            }
        }
    }

    preferences {
        input(name: 'info',    type: 'hidden', title: "<a href='https://github.com/kkossev/Hubitat/wiki/Tuya-Zigbee-mmWave-Sensor' target='_blank'><i>For more info, click on this link to visit the WiKi page</i></a>")
        input name: 'txtEnable', type: 'bool', title: '<b>Enable descriptionText logging</b>', defaultValue: true, description: '<i>Enables command logging.</i>'
        input name: 'logEnable', type: 'bool', title: '<b>Enable debug logging</b>', defaultValue: DEFAULT_DEBUG_LOGGING, description: '<i>Turns on debug logging for 24 hours.</i>'
        // 10/19/2024 - luxThreshold and illuminanceCoeff are defined in illuminanceLib.groovy
        if (('DistanceMeasurement' in DEVICE?.capabilities) && settings?.distanceReporting == null) {   // 10/19/2024 - show the soft 'ignoreDistance' switch only for these old devices that don't have the true distance reporting disabling switch!
            input(name: 'ignoreDistance', type: 'bool', title: '<b>Ignore distance reports</b>', description: 'If not used, ignore the distance reports received every 1 second!', defaultValue: true)
        }
        if (DEVICE?.attributes?.any { it.name == 'zoneStatus' }) {      // SONOFF SNZB-06P24
            input(name: 'ignoreZoneStatus', type: 'bool', title: '<b>Ignore zone status reports</b>', description: 'The sensor reports which zone is occupied about once per second while a person is present. If you do not use the zonesOccupied attribute, turn this on to keep those events out of the event log.', defaultValue: false)
        }
    }
}


// called from processFoundItem() for Linptech radar
Integer skipIfDisabled(int val) {
    if (settings.ignoreDistance == true) {
        logTrace "skipIfDisabled: ignoring distance attribute"
        return null
    }
    return val
}

// called from processFoundItem() for TS0601_YA4FT0W4_RADAR radar
Integer motionOrNotYA4FT0W4(int val) {
    if (val in [1, 2]) {
        handleMotion(true)
    }
    else {
        handleMotion(false)
    }
    return val
}

Integer motionOrNotUXLLNYWP(int val) {
    if (val in [4]) {
        handleMotion(true)
    }
    else if (val in [0]) {
        handleMotion(false)
    }
    return val
}

void customParseIasMessage(final String description) {
    // https://developer.tuya.com/en/docs/iot-device-dev/tuya-zigbee-water-sensor-access-standard?id=K9ik6zvon7orn
    Map zs = zigbee.parseZoneStatusChange(description)
    if (zs.alarm1Set == true) {
        handleMotion(true)
    }
    else {
        handleMotion(false)
    }
}

/*
// called from standardProcessTuyaDP in the commonLib for each Tuya dp report in a Zigbee message
// should always return true, as we are not processing the dp reports here. Actually - not needed to be defined at all!
boolean customProcessTuyaDp(final Map descMap, final int dp, final int dp_id, final int fncmd, final int dp_len=0) {
    return false
}
*/

void customParseE002Cluster(final Map descMap) {
    if (this.respondsTo('ensureCurrentProfileLoaded')) { ensureCurrentProfileLoaded() }
    final Integer value = safeToInt(hexStrToUnsignedInt(descMap.value))
    logTrace "customParseE002Cluster: zigbee received 0xE002 attribute 0x${descMap.attrId} value ${value} (raw ${descMap.value})"
    boolean result = processClusterAttributeFromDeviceProfile(descMap)    // deviceProfileLib
    if (result == false) {
        logWarn "customParseE002Cluster: received unknown 0xE002 attribute 0x${descMap.attrId} (value ${descMap.value})"
    }
}

void customParseFC11Cluster(final Map descMap) {
    if (this.respondsTo('ensureCurrentProfileLoaded')) { ensureCurrentProfileLoaded() }
    // SONOFF SNZB-06P24 reports the progress of the spatial learning (calibration) as a cluster-specific command 0x04,
    // not as an attribute report - such a frame arrives as a 'catchall' and has no attrId/value at all.
    if (descMap.isClusterSpecific == true) {
        if (safeToInt(hexStrToUnsignedInt(descMap.command)) == SONOFF_SPATIAL_LEARNING_CMD) { parseSonoffSpatialLearning(descMap) }
        else { logWarn "customParseFC11Cluster: received unknown 0xFC11 cluster-specific command 0x${descMap.command} (data ${descMap.data})" }
        return
    }
    // not every 0xFC11 attribute holds a number - SNZB-06P24 answers a read of 0x2017 with a ZCL ARRAY (encoding 0x48)
    // of 16 uint8, and hexStrToUnsignedInt() throws NumberFormatException on a value that wide.
    Integer value
    try { value = safeToInt(hexStrToUnsignedInt(descMap.value)) }
    catch (e) {
        logWarn "customParseFC11Cluster: 0xFC11 attribute 0x${descMap.attrId} is not a number (encoding 0x${descMap.encoding}, raw ${descMap.value}) - ignored"
        return
    }
    logTrace "customParseFC11Cluster: zigbee received 0xFC11 attribute 0x${descMap.attrId} value ${value} (raw ${descMap.value})"
    boolean result = processClusterAttributeFromDeviceProfile(descMap)    // deviceProfileLib
    if (result == false) {
        logWarn "customParseFC11Cluster: received unknown 0xFC11 attribute 0x${descMap.attrId} (value ${descMap.value})"
    }
}
void customParseOccupancyCluster(final Map descMap) {
    if (this.respondsTo('ensureCurrentProfileLoaded')) { ensureCurrentProfileLoaded() } 
    final Integer value = safeToInt(hexStrToUnsignedInt(descMap.value))
    logTrace "customParseOccupancyCluster: zigbee received cluster 0x0406 attribute 0x${descMap.attrId} value ${value} (raw ${descMap.value})"
    boolean result = processClusterAttributeFromDeviceProfile(descMap)    // deviceProfileLib
    if (result == false) {
        logWarn "customParseOccupancyCluster: received unknown 0x0406 attribute 0x${descMap.attrId} (value ${descMap.value})"
    }
}

void customParseEC03Cluster(final Map descMap) {
    if (this.respondsTo('ensureCurrentProfileLoaded')) { ensureCurrentProfileLoaded() }
    final Integer value = safeToInt(hexStrToUnsignedInt(descMap.value))
    logTrace "customParseEC03Cluster: zigbee received unknown cluster 0xEC03 attribute 0x${descMap.attrId} value ${value} (raw ${descMap.value})"
}

// called from processFoundItem in deviceProfileLib 
void customProcessDeviceProfileEvent(final Map descMap, final String name, final valueScaled, final String unitText, final String descText) {
    logTrace "customProcessDeviceProfileEvent(${name}, ${valueScaled}) called"
    boolean doNotTrace = isSpammyDPsToNotTrace(descMap)
    Map eventMap = [name: name, value: valueScaled, unit: unitText, descriptionText: descText, type: 'physical', isStateChange: true]
    switch (name) {
        case 'motion' :
            handleMotion(valueScaled == 'active' ? true : false)  // bug fixed 05/30/2024
            break
        case 'illuminance' :
        case 'illuminance_lux' :    // ignore the IAS Zone illuminance reports for HL0SS9OA and 2AAELWXK
            //log.trace "illuminance event received deviceProfile is ${getDeviceProfile()} value=${value} valueScaled=${valueScaled} valueCorrected=${valueCorrected}"
            handleIlluminanceEvent(valueScaled as int)  // TODO : was valueCorrected !!!!! ?? check! TODO !
            break
        case 'zoneEnable' :         // SONOFF SNZB-06P24 - also publish the bitmap as a human readable list of zones
            sendEvent(eventMap)
            sendSonoffZonesEvent('zonesEnabled', safeToInt(valueScaled), 'enabled detection zones', true)
            break
        case 'zoneStatus' :         // SONOFF SNZB-06P24 - arrives about once per second while a person is present
            if (settings?.ignoreZoneStatus == true) {
                logTrace 'zoneStatus report ignored (ignoreZoneStatus is true)'
                break
            }
            sendEvent(eventMap)
            sendSonoffZonesEvent('zonesOccupied', safeToInt(valueScaled), 'occupied zones', false)
            break
        default :
            sendEvent(name : name, value : valueScaled, unit:unitText, descriptionText: descText, type: 'physical', isStateChange: true)    // attribute value is changed - send an event !
            if (!doNotTrace) {
                logTrace "event ${name} sent w/ value ${valueScaled}"
                logInfo "${descText}"   // TODO - send info log only if the value has changed?   // TODO - check whether Info log will be sent also for spammy clusterAttribute ?
            }
            break
    }    
}

List<String> customRefresh() {
    logDebug "customRefresh()"
    List<String> cmds = []
    cmds += refreshFromDeviceProfileList()
    return cmds
}

void customUpdated() {
    logDebug "customUpdated()"
    List<String> cmds = []
    if ('DistanceMeasurement' in DEVICE?.capabilities) {
        if (settings?.ignoreDistance == true) {
            device.deleteCurrentState('distance')
            logDebug "customUpdated: ignoreDistance is true ->deleting the distance state"
        }
        else {
            logDebug "customUpdated: ignoreDistance is ${settings?.ignoreDistance}"
        }
    }

    // Read-and-clear: was setDeviceNameAndProfile() just run successfully earlier in THIS SAME execution
    // (e.g. as part of a loadAllDefaults() chain)? If so, trust that fresh result unconditionally and skip
    // the forcedProfile check entirely - Hubitat's 'settings' binding does not reflect updateSetting()/
    // removeSetting() calls made earlier in the same run, so settings.forcedProfile can look stale here
    // even though it was just correctly synced (or deleted) moments ago in this very execution.
    // Compared by time: 'state' outlives the execution, so a detection that is not followed by updated() must not
    // make the user's next manual profile change be ignored.
    boolean justAutoDetected = (now() - ((state.profilesV4?.autoDetectedAt ?: 0) as Long)) < 5000
    if (state.profilesV4 != null) { state.profilesV4.remove('autoDetectedAt') }

    boolean profileChanged = false
    if (justAutoDetected) {
        logDebug "customUpdated: profile was just freshly auto-detected in this run (deviceProfile=${state.deviceProfile}) - skipping forcedProfile check (settings may be stale within this execution)"
    }
    else if (settings?.forcedProfile != null) {
        String forcedProfileKey = getProfileKey(settings?.forcedProfile)
        String lastAutoSyncedProfile = state.profilesV4?.lastAutoSyncedProfile
        logDebug "current state.deviceProfile=${state.deviceProfile}, settings.forcedProfile=${settings?.forcedProfile}, getProfileKey()=${forcedProfileKey}, lastAutoSyncedProfile=${lastAutoSyncedProfile}"
        if (forcedProfileKey != state.deviceProfile) {
            if (forcedProfileKey == lastAutoSyncedProfile && shouldDetectDeviceProfile()) {    // only while undetected: re-selecting the auto-detected profile after a manual change is deliberate
                // forcedProfile still holds whatever auto-detection itself last wrote there (e.g. a stale
                // value left over from a previous device that used to occupy this DNI) - state.deviceProfile
                // has since been (re)detected to something else, so trust the fresh fingerprint match instead
                // of silently overwriting it with the stale dropdown value. Not a deliberate user override.
                logDebug "forcedProfile (${forcedProfileKey}) matches the last auto-synced value, not the current deviceProfile (${state.deviceProfile}) - ignoring as stale, not a deliberate override"
            } else {
                // forcedProfile points somewhere neither auto-detection nor the current state agrees with -
                // this is a deliberate user-chosen override, honor it
                logInfo "changing the device profile from ${state.deviceProfile} to ${forcedProfileKey}"
                state.deviceProfile = forcedProfileKey
                g_currentProfilesV4?.remove(device?.deviceNetworkId)    // drop the cached old profile, otherwise its DPs and preferences stay in use
                initializeVars(fullInit = false)
                profileChanged = true
                runIn(2, 'applyNewProfilePreferences', [overwrite: true])
            }
        }
    }
    /* groovylint-disable-next-line EmptyElseBlock */
    else {
        logDebug "forcedProfile is not set"
    }

    // Itterates through all settings and calls setPar() for each setting
    // (not right after a profile change - the settings still hold the values of the previous profile)
    if (justAutoDetected) { runIn(2, 'updateAllPreferences', [overwrite: true]) }   // Load All Defaults: the settings still hold the old values in this run
    else if (!profileChanged) { updateAllPreferences() }

    if (getDeviceProfile() == 'SONOFF_SNZB-06P_RADAR') {
        setRefreshRequest() 
        runIn(2, customRefresh, [overwrite: true])
    }
}

// Scheduled by customUpdated() after a manual profile change. Must run after Save Preferences has completed, because
// the platform writes the values submitted from the page (the previous profile's ones) over any updateSetting() made in updated().
void applyNewProfilePreferences() {
    logDebug "applyNewProfilePreferences: deviceProfile=${state.deviceProfile}"
    DEVICE?.preferences?.each { name, value ->
        if (!(value.toString() in ['true', 'false'])) { device.removeSetting(name.toString()) }   // some preferences have no default value to overwrite the old one
    }
    resetPreferencesToDefaults(true)
    runIn(1, 'updateAllPreferences', [overwrite: true])     // in a new execution, 'settings' are not refreshed in this one
    logInfo 'press F5 to refresh the page'
}

void customResetStats() {
    logDebug "customResetStats()"
    state.gitHubV4 = [:]
    state.profilesV4 = [:]
}

void customInitialize() {
    logDebug "customInitialize()"
    g_OneTimeProfileLoadAttempted = false
    g_currentProfilesV4?.remove(device?.deviceNetworkId)    // Load All Defaults re-detects the profile - drop the cached old one
    /*
    clearProfilesCache()    // deviceProfileLib
    ensureProfilesLoaded()
    ensureCurrentProfileLoaded()
    */
}

void customInitializeVars(final boolean fullInit=false) {
    logDebug "customInitializeVars(${fullInit})"
    if (shouldDetectDeviceProfile()) {
        setDeviceNameAndProfile()               // in deviceProfileiLib.groovy
    }
    if (fullInit == true) {
        resetPreferencesToDefaults()
    }
    if (fullInit == true || settings?.ignoreDistance == null) { device.updateSetting('ignoreDistance', true) }
    if (fullInit == true || state.motionStarted == null) { state.motionStarted = unix2formattedDate(now()) }
    if (fullInit == true || state.gitHubV4 == null) { state.gitHubV4 = [:] }
    // NOT unconditionally reset on fullInit like the other state maps above: setDeviceNameAndProfile() (called
    // earlier in this same fullInit cycle, just above) may have already written lastAutoSyncedProfile/autoDetectedAt
    // into it - wiping it here would erase that and reintroduce the stale-forcedProfile-wins bug on every full reset.
    if (state.profilesV4 == null) { state.profilesV4 = [:] }
    if (fullInit || settings?.healthCheckInterval == null) { device.updateSetting('healthCheckInterval', [value: '60', type: 'enum']) }
    if (fullInit || settings?.advancedOptions == null) { device.updateSetting('advancedOptions', [value: true, type: 'bool']) } // since ver 4.1.0
    resetCooldownFlag()
}

void customInitEvents(final boolean fullInit=false) {
    logDebug "customInitEvents()"
    if (getDeviceProfile() == 'TS0601_BLACK_SQUARE_RADAR') {
        sendEvent(name: 'WARNING', value: 'EXTREMLY SPAMMY DEVICE!', descriptionText: 'This device bombards the hub every 4 seconds!')
        logWarn "customInitEvents: ${device.displayName} is a known spammy device!"
        logInfo 'This device bombards the hub every 4 seconds!'
    }
    if (!state.deviceProfile || state.deviceProfile == UNKNOWN) {
        String unknown = "<b>UNKNOWN</b> mmWave model/manufacturer ${device.getDataValue('model')}/${device.getDataValue('manufacturer')}"
        sendEvent(name: 'WARNING', value: unknown, descriptionText: 'Device profile is not set')
        logInfo unknown
        logWarn unknown
    }
    if (fullInit == true || device.currentValue('motion') == null) {
        sendEvent(name: 'motion', value: 'unknown', descriptionText: 'Motion state is unknown', type: 'digital', isStateChange: true)
    }
}

void customcheckDriverVersion(final Map stateCopy) {
    logDebug "customcheckDriverVersion()"
}

void updateIndicatorLight() {
    if (settings?.indicatorLight != null && getDeviceProfile() == 'TS0601_BLACK_SQUARE_RADAR') {
        // in the old 4-in-1 driver we used the Tuya command 0x11 to restore the LED on/off configuration
        // dont'know what command "11" means, it is sent by the square black radar when powered on. Will use it to restore the LED on/off configuration :)
        ArrayList<String> cmds = []
        int value = safeToInt(settings.indicatorLight)
        String dpValHex = zigbee.convertToHexString(value as int, 2)
        cmds = sendTuyaCommand('67', DP_TYPE_BOOL, dpValHex)       // TODO - refactor!
        if (settings?.logEnable) log.info "${device.displayName} updating indicator light to : ${(value ? 'ON' : 'OFF')} (${value})"
        sendZigbeeCommands(cmds)
    }
}

void customParseZdoClusters(final Map descMap){
    if (descMap.clusterInt == 0x0013 && getDeviceProfile() == 'TS0601_BLACK_SQUARE_RADAR') {  // device announcement
        updateIndicatorLight()
    }
}

void customParseTuyaCluster(final Map descMap) {
    standardParseTuyaCluster(descMap)  // commonLib
}

void customParseIlluminanceCluster(final Map descMap) {
    if (descMap.value == null || descMap.value == 'FFFF') { return } // invalid or unknown value
    if (DEVICE?.device?.ignoreIAS == true) { 
        logDebug "customCustomParseIlluminanceCluster: ignoring IAS reporting device"
        return 
    }    // ignore IAS devices
    standardParseIlluminanceCluster(descMap)  // illuminance.lib
}

void formatAttrib() {
    logDebug "trapped formatAttrib() from the 4-in-1 driver..."
}

/*
 * -----------------------------------------------------------------------------
 * SONOFF SNZB-06P24 - detection zones and spatial learning (calibration)
 * Cluster 0xFC11, manufacturer code 0x1286 (Shenzhen Coolkit)
 * References : Zigbee2MQTT src/devices/sonoff.ts, ZHA quirk PR zigpy/zha-device-handlers#4907
 * -----------------------------------------------------------------------------
*/

@Field static final Integer SONOFF_FC11_CLUSTER = 0xFC11
@Field static final String  SONOFF_MFG_CODE     = '0x1286'
@Field static final Integer SONOFF_SPATIAL_LEARNING_CMD = 0x04
@Field static final Integer SONOFF_ZONES_COUNT  = 7
@Field static final Integer SONOFF_LEARNING_DEFAULT_TIMEOUT = 90     // seconds - used until the device tells us the real duration
@Field static final Integer SONOFF_LEARNING_GRACE = 15               // seconds added on top of the duration reported by the device
@Field static final List<String> SONOFF_ZONE_RANGES = ['0-1m', '1-1.5m', '1.5-2m', '2-2.5m', '2.5-3m', '3-3.5m', '3.5-4m']

// Zone 1 occupies BOTH bit 0 and bit 1 (the device merges the two 0.5 m slots), zones 2..7 use bit 2..bit 7.
private int sonoffZoneBitMask(final int zone) { return zone == 1 ? 0x03 : (1 << zone) }

private String sonoffZonesToString(final int bitmap) {
    List<String> zones = []
    for (int z = 1; z <= SONOFF_ZONES_COUNT; z++) {
        if ((bitmap & sonoffZoneBitMask(z)) != 0) { zones.add(z.toString()) }
    }
    return zones.isEmpty() ? 'none' : zones.join(',')
}

// infoLog=false for zonesOccupied : the device pushes it about once per second while a person is present,
// so it must not fill the log with Info lines. The event is still sent, that is what automations subscribe to.
private void sendSonoffZonesEvent(final String attribName, final int bitmap, final String what, final boolean infoLog) {
    String zones = sonoffZonesToString(bitmap)
    String descText = "${what}: ${zones}"
    sendEvent(name: attribName, value: zones, descriptionText: descText, type: 'physical')
    if (infoLog) { logInfo "${descText} (bitmap 0x${zigbee.convertToHexString(bitmap & 0xFF, 2)})" }
    else { logDebug "${descText} (bitmap 0x${zigbee.convertToHexString(bitmap & 0xFF, 2)})" }
}

private String sonoffZonesHelp() {
    List<String> help = []
    for (int z = 1; z <= SONOFF_ZONES_COUNT; z++) { help.add("${z}=${SONOFF_ZONE_RANGES[z - 1]}") }
    return help.join(' ')
}

List<String> customSetZoneEnable(final int bitmap) {
    return sonoffWriteZoneEnable(bitmap)
}

private List<String> sonoffWriteZoneEnable(final int bitmap) {
    int bm = bitmap & 0xFF
    int wireValue = bm << 8
    logInfo "setting the enabled detection zones to ${sonoffZonesToString(bm)} (bitmap 0x${zigbee.convertToHexString(bm, 2)})"
    device.updateSetting('zoneEnable', [value: bm.toString(), type: 'number'])
    // SNZB-06P24 consumes this BITMAP16 write in big-endian byte order. Hubitat serializes ZCL 0x19
    // little-endian, so pre-swap the logical low-byte bitmap to put 00 XX on the wire.
    return zigbee.writeAttribute(
        SONOFF_FC11_CLUSTER, 0x2016, 0x19, wireValue,
        ['mfgCode': SONOFF_MFG_CODE], delay = 200
    ) + zigbee.readAttribute(
        SONOFF_FC11_CLUSTER, 0x2016,
        ['mfgCode': SONOFF_MFG_CODE], delay = 500
    )
}

// sendCommand('setZone', '<zone 1..7> <on|off>')  e.g.  setZone('3 off')
List<String> setZone(String val = null) {
    if (val == null || val.trim().isEmpty()) {
        logInfo "setZone: expected '&lt;zone&gt; &lt;on|off&gt;', for example <b>3 off</b> . Zone ranges: ${sonoffZonesHelp()}"
        return []
    }
    List<String> parts = val.trim().toLowerCase().split('[\\s,:=]+') as List<String>
    int zone = safeToInt(parts[0], -1)
    if (zone < 1 || zone > SONOFF_ZONES_COUNT) {
        logWarn "setZone: invalid zone '${parts[0]}' - must be 1..${SONOFF_ZONES_COUNT} (${sonoffZonesHelp()})"
        return []
    }
    boolean enable = true
    if (parts.size() > 1) { enable = !(parts[1] in ['off', '0', 'false', 'no', 'disable', 'disabled']) }
    // the last value reported by the device is the most authoritative one, the preference is the fallback
    int bitmap = safeToInt(device.currentValue('zoneEnable'), safeToInt(settings?.zoneEnable, 0xFF))
    int mask = sonoffZoneBitMask(zone)
    int newBitmap = enable ? (bitmap | mask) : (bitmap & ~mask)
    if (newBitmap == bitmap) {
        logInfo "setZone: zone ${zone} (${SONOFF_ZONE_RANGES[zone - 1]}) is already ${enable ? 'enabled' : 'disabled'}"
        return []
    }
    logInfo "setZone: ${enable ? 'enabling' : 'disabling'} zone ${zone} (${SONOFF_ZONE_RANGES[zone - 1]})"
    return sonoffWriteZoneEnable(newBitmap)
}

// sendCommand('setAllZones', 'all' | 'none' | '1,2,5')
List<String> setAllZones(String val = null) {
    if (val == null || val.trim().isEmpty()) {
        logInfo "setAllZones: expected <b>all</b>, <b>none</b>, or a list of zones such as <b>1,2,5</b> . Zone ranges: ${sonoffZonesHelp()}"
        return []
    }
    String v = val.trim().toLowerCase()
    int bitmap = 0
    if (v in ['all', 'on', 'enable', 'enabled']) {
        for (int z = 1; z <= SONOFF_ZONES_COUNT; z++) { bitmap |= sonoffZoneBitMask(z) }
    }
    else if (v in ['none', 'off', 'disable', 'disabled']) {
        bitmap = 0
    }
    else {
        for (String p : v.split('[\\s,;]+')) {
            int z = safeToInt(p, -1)
            if (z < 1 || z > SONOFF_ZONES_COUNT) {
                logWarn "setAllZones: invalid zone '${p}' - must be 1..${SONOFF_ZONES_COUNT} (${sonoffZonesHelp()})"
                return []
            }
            bitmap |= sonoffZoneBitMask(z)
        }
    }
    return sonoffWriteZoneEnable(bitmap)
}

// little-endian hex string of the lowest 'bytes' bytes of value, as expected by the SONOFF payload
private String sonoffLongToLeHex(final long value, final int bytes) {
    StringBuilder sb = new StringBuilder()
    long v = value
    for (int i = 0; i < bytes; i++) {
        sb.append(zigbee.convertToHexString((int)(v & 0xFFL), 2))
        v = v >>> 8
    }
    return sb.toString()
}

// reads 'len' little-endian bytes starting at 'offset' from a catchall data list
private Long sonoffLeHexToLong(final List<String> data, final int offset, final int len) {
    if (data == null || data.size() < (offset + len)) { return null }
    StringBuilder sb = new StringBuilder()
    for (int i = offset + len - 1; i >= offset; i--) { sb.append(data[i]) }
    try { return Long.parseLong(sb.toString(), 16) }
    catch (e) { logWarn "sonoffLeHexToLong: exception ${e} caught while parsing '${sb}'" ; return null }
}

private void sendSpatialLearningStateEvent(final String value, final String descText) {
    sendEvent(name: 'spatialLearningState', value: value, descriptionText: descText, type: 'digital', isStateChange: true)
}

// sendCommand('spatialLearning') - starts the space learning calibration. The room must be EMPTY while it runs!
List<String> spatialLearning(String val = null) {
    // sub command 0x00 = start, followed by an uint64 little-endian sequence number (the current time in milliseconds)
    String payload = '00' + sonoffLongToLeHex(now(), 8)
    logInfo 'spatialLearning: starting the spatial learning (calibration) - LEAVE THE ROOM and keep it empty until it completes!'
    sendSpatialLearningStateEvent('learning', 'spatial learning was started')
    runIn(SONOFF_LEARNING_DEFAULT_TIMEOUT, 'spatialLearningTimeout', [overwrite: true])
    return zigbee.command(SONOFF_FC11_CLUSTER, SONOFF_SPATIAL_LEARNING_CMD, ['mfgCode': SONOFF_MFG_CODE], 200, payload)
}

void spatialLearningTimeout() {
    if (device.currentValue('spatialLearningState') == 'learning') {
        logWarn 'spatialLearning: timed out - the device did not report the result of the calibration'
        sendSpatialLearningStateEvent('timeout', 'spatial learning timed out')
    }
}

// cluster 0xFC11 cluster-specific command 0x04 sent by the device : sub command 0x01 = accepted, 0x02 = finished
void parseSonoffSpatialLearning(final Map descMap) {
    List<String> data = descMap.data as List<String>
    if (data == null || data.isEmpty()) {
        logWarn "parseSonoffSpatialLearning: empty payload (descMap=${descMap})"
        return
    }
    logDebug "parseSonoffSpatialLearning: raw payload ${data}"
    int subCmd = safeToInt(hexStrToUnsignedInt(data[0]))
    switch (subCmd) {
        case 0x01 :     // start acknowledge : sequence (uint64 LE) + expected end time (uint64 LE)
            Long seq = sonoffLeHexToLong(data, 1, 8)
            Long expectedEnd = sonoffLeHexToLong(data, 9, 8)
            if (seq == null || expectedEnd == null) {
                logWarn "parseSonoffSpatialLearning: sub command 0x01 with a too short payload ${data}"
                return
            }
            long durationMs = expectedEnd - seq
            if (durationMs < 0L) { durationMs = 0L }
            int duration = (int)(durationMs.intdiv(1000L))
            logInfo "spatialLearning: accepted by the device, it will take ${duration} seconds - keep the room EMPTY!"
            sendSpatialLearningStateEvent('learning', "spatial learning is running, ${duration} seconds remaining")
            runIn(duration + SONOFF_LEARNING_GRACE, 'spatialLearningTimeout', [overwrite: true])
            break
        case 0x02 :     // result : sequence (uint64 LE) + state (uint8) + reason (uint8)
            if (data.size() < 11) {
                logWarn "parseSonoffSpatialLearning: sub command 0x02 with a too short payload ${data}"
                return
            }
            int learnState = safeToInt(hexStrToUnsignedInt(data[9]))
            int reason = safeToInt(hexStrToUnsignedInt(data[10]))
            unschedule('spatialLearningTimeout')
            if (learnState == 0x00 && reason == 0x00) {
                logInfo 'spatialLearning: completed successfully'
                sendSpatialLearningStateEvent('success', 'spatial learning completed successfully')
            }
            else {
                logWarn "spatialLearning: FAILED (state=${learnState} reason=${reason})"
                sendSpatialLearningStateEvent('failed', "spatial learning failed (state=${learnState} reason=${reason})")
            }
            break
        default :
            logWarn "parseSonoffSpatialLearning: unknown sub command 0x${data[0]} (payload ${data})"
            break
    }
}

/*
 * -----------------------------------------------------------------------------
 * Bindings and reporting configuration, driven by the optional 'configureReporting'
 * section of the device profile. Profiles that do not declare it are not affected.
 *
 * Note on the 'bind' list : zigbee.configureReporting() already emits its own 'zdo bind' for the
 * cluster it configures, so a cluster that has a 'reporting' entry must NOT also be listed under
 * 'bind' - that just sends the same bind twice. Use 'bind' only for clusters you want bound
 * without configuring any reporting on them.
 * -----------------------------------------------------------------------------
*/

private Integer hexStringToIntSafe(final String hex) {
    if (hex == null) { return null }
    String s = hex.trim()
    if (s.toLowerCase().startsWith('0x')) { s = s.substring(2) }
    try { return Integer.parseInt(s, 16) }
    catch (e) { logWarn "hexStringToIntSafe: invalid hex value '${hex}'" ; return null }
}

List<String> customConfigureDevice() {
    List<String> cmds = []
    if (this.respondsTo('ensureCurrentProfileLoaded')) { ensureCurrentProfileLoaded() }
    Map cfg = DEVICE?.configureReporting as Map
    if (cfg == null || cfg.isEmpty()) {
        logDebug "customConfigureDevice: no 'configureReporting' section in the ${getDeviceProfile()} profile - nothing to bind or configure"
        return cmds
    }
    ((cfg.bind ?: []) as List).each { bindCluster ->
        Integer clusterInt = hexStringToIntSafe(bindCluster as String)
        if (clusterInt == null) { return }
        String clusterHex = zigbee.convertToHexString(clusterInt, 4)
        logDebug "customConfigureDevice: binding cluster 0x${clusterHex}"
        cmds += ["zdo bind 0x${device.deviceNetworkId} 0x01 0x01 0x${clusterHex} {${device.zigbeeId}} {}", 'delay 251']
    }
    ((cfg.reporting ?: []) as List).each { entry ->
        Map r = entry as Map
        String at = r?.at as String
        if (at == null || !at.contains(':')) { logWarn "customConfigureDevice: invalid reporting entry ${r}" ; return }
        Integer clusterInt = hexStringToIntSafe(at.split(':')[0])
        Integer attrInt    = hexStringToIntSafe(at.split(':')[1])
        Integer dt         = hexStringToIntSafe(r.dt as String)
        if (clusterInt == null || attrInt == null || dt == null) { logWarn "customConfigureDevice: invalid reporting entry ${r}" ; return }
        int minTime = safeToInt(r.min, 0)
        int maxTime = safeToInt(r.max, 3600)
        // discrete data types (bitmaps, enums, booleans) must be configured WITHOUT a reportable change value
        Integer delta = r.containsKey('delta') ? safeToInt(r.delta, 0) : null
        Map opts = r.mfgCode != null ? ['mfgCode': r.mfgCode as String] : [:]
        logDebug "customConfigureDevice: configuring reporting for ${at} dt=0x${zigbee.convertToHexString(dt, 2)} min=${minTime} max=${maxTime} delta=${delta}"
        cmds += zigbee.configureReporting(clusterInt, attrInt, dt, minTime, maxTime, delta, opts, 251)
    }
    logDebug "customConfigureDevice: cmds=${cmds}"
    return cmds
}



// -------------- new test functions - add here !!! -------------------------


// cacheTest command - manage and inspect cached data structures (currently g_deviceProfilesV4)
void cacheTest(String action) {
    String act = (action ?: 'Info').trim()
    switch(act) {
        case 'Info':
            profilesV4info()    // in deviceProfileLib
            break
        case 'Initialize':
            clearProfilesCacheInfo()  
            boolean ok = ensureProfilesLoaded()
            logInfo "cacheTest Initialize: ensureProfilesLoaded(${DEFAULT_PROFILES_FILENAME}) -> ${ok}; size now ${g_deviceProfilesV4.size()}"
            ok = ensureCurrentProfileLoaded()
            logInfo "cacheTest Initialize: ensureCurrentProfileLoaded() -> ${ok}; current profile now ${state.deviceProfile}"
            break
        case 'currentProfilesV4 Dump':
            if (g_currentProfilesV4?.isEmpty()) {
                logInfo "cacheTest g_currentProfilesV4 Dump: g_currentProfilesV4 is empty"
            } else {
                logInfo "cacheTest g_currentProfilesV4 Dump: dumping entire g_currentProfilesV4 map:"
                g_currentProfilesV4.each { dni, profileData ->
                    logInfo "cacheTest g_currentProfilesV4 Dump: DNI '${dni}' -> ${profileData}"
                }
                logInfo "cacheTest g_currentProfilesV4 Dump: completed"
            }
            break
        case 'Clear':
            clearProfilesCacheInfo()    // in deviceProfileLib
            break
        default:
            logWarn "cacheTest: unknown action '${action}'"
    }
}


void testFunc( par) {
    parse('catchall: 0104 EF00 01 01 0040 00 7770 01 00 0000 02 01 00556701000100') 
}


void test(String par) {
    long startTime = now()
    logWarn "test() started at ${startTime}"

    /*
    //parse('catchall: 0104 EF00 01 01 0040 00 E03B 01 00 0000 02 01 00556701000100')
    def parpar = 'catchall: 0104 EF00 01 01 0040 00 E03B 01 00 0000 02 01 00556701000100'
    catchall: 0104 EF00 01 01 0040 00 E03B 01 00 0000 02 01 00EB0104000100

    for (int i=0; i<100; i++) { 
        testFunc(parpar) 
    }
*/

    //uri = "http://${location.hub.localIP}:8080/local/deviceProfilesV4_mmWave_TS0601_TUYA_RADAR.json"
    uri = "http://${location.hub.localIP}:8080/local/deviceProfilesV4_mmWave.json"

    def params = [
        uri: uri,
        textParser: true,
    ]

    try {
        httpGet(params) { resp ->
            if(resp!= null) {
                def data = resp.getData();
                def jsonSlurper = new JsonSlurper();
                def parse = jsonSlurper.parseText("${data}");
                logDebug "test() read ${data.length} chars from ${uri}"
                logDebug "test() parse has ${parse?.keySet()?.size() ?: 0} top-level keys: ${parse?.keySet() ?: 'null'}"
                if (parse?.deviceProfiles != null) {
                    logDebug "test() parse.deviceProfiles has ${parse.deviceProfiles?.size() ?: 0} profiles: ${parse.deviceProfiles?.keySet() ?: 'null'}"
                    resetCooldownFlag()
                } else {
                    logWarn "test() parse.deviceProfiles is null"
                }
                
            }
            else {
                log.error "Null Response"
            }
        }
    } catch (exception) {
        log.error "Connection Exception: ${exception.message}"
        return null;
    }

    long endTime = now()
    logWarn "test() ended at ${endTime} (duration ${endTime - startTime}ms)"
}


// /////////////////////////////////////////////////////////////////// Libraries //////////////////////////////////////////////////////////////////////
// ~~~~~ start include (144) kkossev.commonLib ~~~~~
/* groovylint-disable CompileStatic, DuplicateListLiteral, DuplicateMapLiteral, DuplicateNumberLiteral, DuplicateStringLiteral, ImplicitClosureParameter, ImplicitReturnStatement, InsecureRandom, LineLength, MethodCount, MethodReturnTypeRequired, MethodSize, NglParseError, NoDouble, ParameterName, PublicMethodsBeforeNonPublicMethods, StaticMethodsBeforeInstanceMethods, UnnecessaryGetter, UnnecessaryGroovyImport, UnnecessaryObjectReferences, UnnecessaryPackageReference, UnnecessaryPublicModifier, UnnecessarySetter, UnusedImport, UnusedPrivateMethod, VariableName */ // library marker kkossev.commonLib, line 1
library( // library marker kkossev.commonLib, line 2
    base: 'driver', author: 'Krassimir Kossev', category: 'zigbee', description: 'Common ZCL Library', name: 'commonLib', namespace: 'kkossev', // library marker kkossev.commonLib, line 3
    importUrl: 'https://raw.githubusercontent.com/kkossev/Hubitat/refs/heads/development/Libraries/commonLib.groovy', documentationLink: 'https://github.com/kkossev/Hubitat/wiki/libraries-commonLib', // library marker kkossev.commonLib, line 4
    version: '4.1.1' // library marker kkossev.commonLib, line 5
) // library marker kkossev.commonLib, line 6
/* // library marker kkossev.commonLib, line 7
  *  Common ZCL Library // library marker kkossev.commonLib, line 8
  * // library marker kkossev.commonLib, line 9
  *  Licensed Virtual the Apache License, Version 2.0 (the "License"); you may not use this file except // library marker kkossev.commonLib, line 10
  *  in compliance with the License. You may obtain a copy of the License at: // library marker kkossev.commonLib, line 11
  * // library marker kkossev.commonLib, line 12
  *      http://www.apache.org/licenses/LICENSE-2.0 // library marker kkossev.commonLib, line 13
  * // library marker kkossev.commonLib, line 14
  *  Unless required by applicable law or agreed to in writing, software distributed under the License is distributed // library marker kkossev.commonLib, line 15
  *  on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License // library marker kkossev.commonLib, line 16
  *  for the specific language governing permissions and limitations under the License. // library marker kkossev.commonLib, line 17
  * // library marker kkossev.commonLib, line 18
  * This library is inspired by @w35l3y work on Tuya device driver (Edge project). // library marker kkossev.commonLib, line 19
  * For a big portions of code all credits go to Jonathan Bradshaw. // library marker kkossev.commonLib, line 20
  * // library marker kkossev.commonLib, line 21
  * // library marker kkossev.commonLib, line 22
  * ver. 1.0.0  2022-06-18 kkossev  - first beta version // library marker kkossev.commonLib, line 23
  * .............................. // library marker kkossev.commonLib, line 24
  * ver. 3.5.2  2025-08-13 kkossev  - Status attribute renamed to _status_ // library marker kkossev.commonLib, line 25
  * ver. 4.0.0  2025-09-17 kkossev  - deviceProfileV4; HOBEIAN as Tuya device; customInitialize() hook; // library marker kkossev.commonLib, line 26
  * ver. 4.0.1  2025-10-14 kkossev  - added clusters 0xFC80 and 0xFC81 // library marker kkossev.commonLib, line 27
  * ver. 4.0.2  2025-10-18 kkossev  - added tuyaDelay in sendTuyaCommand() // library marker kkossev.commonLib, line 28
  * ver. 4.0.3  2025-10-18 kkossev  - added ignoreDuplicatedZigbeeMessages setting; DIGITAL_TIMER increased to 5000 ms // library marker kkossev.commonLib, line 29
  * ver. 4.0.4  2026-06-04 kkossev  - added ED00 cluster; // library marker kkossev.commonLib, line 30
  * ver. 4.0.5  2026-08-03 kkossev  - bug fixes // library marker kkossev.commonLib, line 31
  * ver. 4.1.0  2026-08-05 kkossev  - the administrative commands drop-down moved from configure(par) to the new deviceUtilities(par) command, so that configure() is again a plain Configuration capability button; removed the two separator entries from ConfigureOpts; configureHelp() is callable again and shows the command list and a '_status_' event when nothing was selected; do not use 'defaultValue' in a command parameter - it does not preselect the drop-down, but it IS submitted when Run is pressed without a selection!; configure() now shows a 'sleepy devices can not be configured' warning text; ping() icon changed to the antenna bars; added a one-click 'loadAllDefaults' command button // library marker kkossev.commonLib, line 32
  * ver. 4.1.1  2026-08-23 kkossev  - (dev. branch) bug fix: quoted the respondsTo('processTuyaDPfromDeviceProfile') argument in standardProcessTuyaDP(); the bare identifier threw a NullPointerException in drivers without deviceProfileLib; cosmetic: parse() and standardAndCustomParseCluster() log the cluster id from clusterId/clusterInt when descMap.cluster is null (catchall messages), instead of 'cluster:0xnull'; removed a stray '}' from the healthStatus warning text // library marker kkossev.commonLib, line 33
  * // library marker kkossev.commonLib, line 34
  *                                   TODO: change the offline threshold to 2  // library marker kkossev.commonLib, line 35
  *                                   TODO: add GetInfo (endpoints list) command (in the 'Tuya Device' driver?) // library marker kkossev.commonLib, line 36
  *                                   TODO: make the configure() without parameter smart - analyze the State variables and call delete states.... call ActiveAndpoints() or/amd initialize() or/and configure() // library marker kkossev.commonLib, line 37
  *                                   TODO: check - offlineCtr is not increasing? (ZBMicro); // library marker kkossev.commonLib, line 38
  *                                   TODO: check deviceCommandTimeout() // library marker kkossev.commonLib, line 39
  *                                   TODO: when device rejoins the network, read the battery percentage again (probably in custom handler, not for all devices) // library marker kkossev.commonLib, line 40
  *                                   TODO: refresh() to include updating the softwareBuild data version // library marker kkossev.commonLib, line 41
  *                                   TODO: map the ZCL powerSource options to Hubitat powerSource options // library marker kkossev.commonLib, line 42
  *                                   TODO: MOVE ZDO counters to health state? // library marker kkossev.commonLib, line 43
  *                                   TODO: refresh() to bypass the duplicated events and minimim delta time between events checks // library marker kkossev.commonLib, line 44
  *                                   TODO: Versions of the main module + included libraries (in the 'Tuya Device' driver?) // library marker kkossev.commonLib, line 45
  *                                   TODO: disableDefaultResponse for Tuya commands // library marker kkossev.commonLib, line 46
  * // library marker kkossev.commonLib, line 47
*/ // library marker kkossev.commonLib, line 48

String commonLibVersion() { '4.1.1' } // library marker kkossev.commonLib, line 50
String commonLibStamp() { '2026/08/23 4:28 PM' } // library marker kkossev.commonLib, line 51

import groovy.transform.Field // library marker kkossev.commonLib, line 53
import hubitat.device.HubMultiAction // library marker kkossev.commonLib, line 54
import hubitat.device.Protocol // library marker kkossev.commonLib, line 55
import hubitat.helper.HexUtils // library marker kkossev.commonLib, line 56
import hubitat.zigbee.zcl.DataType // library marker kkossev.commonLib, line 57
import java.util.concurrent.ConcurrentHashMap // library marker kkossev.commonLib, line 58
import groovy.json.JsonOutput // library marker kkossev.commonLib, line 59
import groovy.transform.CompileStatic // library marker kkossev.commonLib, line 60
import java.math.BigDecimal // library marker kkossev.commonLib, line 61

metadata { // library marker kkossev.commonLib, line 63
        if (_DEBUG) { // library marker kkossev.commonLib, line 64
            command 'test', [[name: 'test', type: 'STRING', description: 'test', defaultValue : '']] // library marker kkossev.commonLib, line 65
            command 'testParse', [[name: 'testParse', type: 'STRING', description: 'testParse', defaultValue : '']] // library marker kkossev.commonLib, line 66
            command 'tuyaTest', [ // library marker kkossev.commonLib, line 67
                [name:'dpCommand', type: 'STRING', description: 'Tuya DP Command', constraints: ['STRING']], // library marker kkossev.commonLib, line 68
                [name:'dpValue',   type: 'STRING', description: 'Tuya DP value', constraints: ['STRING']], // library marker kkossev.commonLib, line 69
                [name:'dpType',    type: 'ENUM',   constraints: ['DP_TYPE_VALUE', 'DP_TYPE_BOOL', 'DP_TYPE_ENUM'], description: 'DP data type'] // library marker kkossev.commonLib, line 70
            ] // library marker kkossev.commonLib, line 71
        } // library marker kkossev.commonLib, line 72

        // common capabilities for all device types // library marker kkossev.commonLib, line 74
        capability 'Configuration' // library marker kkossev.commonLib, line 75
        capability 'Refresh' // library marker kkossev.commonLib, line 76
        capability 'HealthCheck' // library marker kkossev.commonLib, line 77
        capability 'PowerSource'       // powerSource - ENUM ["battery", "dc", "mains", "unknown"] // library marker kkossev.commonLib, line 78

        // common attributes for all device types // library marker kkossev.commonLib, line 80
        attribute 'healthStatus', 'enum', ['unknown', 'offline', 'online'] // library marker kkossev.commonLib, line 81
        attribute 'rtt', 'number' // library marker kkossev.commonLib, line 82
        attribute '_status_', 'string' // library marker kkossev.commonLib, line 83

        // common commands for all device types // library marker kkossev.commonLib, line 85
        // 'configure' below carries a description-only parameter map (NO 'type' key!), exactly like ping and refresh - it just renders the help text under the button and submits nothing. // library marker kkossev.commonLib, line 86
        // NEVER give it a typed parameter: an ENUM here used to shadow the no-argument configure() of capability 'Configuration', making the dispatch depend on whether the platform happened to supply a value. // library marker kkossev.commonLib, line 87
        command 'configure', [[name:"✋ This button can not configure battery-powered 'sleepy' devices. Pair the device again to your hub, without deleting it!"]] // library marker kkossev.commonLib, line 88
        command 'deviceUtilities', [[name:'⚙️ Advanced administrative and diagnostic commands • Use only when troubleshooting or reconfiguring the device', type: 'ENUM', constraints: ConfigureOpts.keySet() as List<String>]]    // do NOT add a 'defaultValue' here! The drop-down still displays '- No selection -', but the platform submits the defaultValue when Run is pressed - i.e. an un-selected Run silently executed 'LOAD ALL DEFAULTS' (tested on C-8 Pro 2.5.1.143) // library marker kkossev.commonLib, line 89
        // one-click shortcut for the most used deviceUtilities entry. Description-only parameter map again - NEVER give loadAllDefaults a typed parameter: deviceUtilities dispatches it as "$func"() with no arguments, so an un-selected Run would hit the no-argument overload and wipe the device immediately. // library marker kkossev.commonLib, line 90
        command 'loadAllDefaults', [[name:'⚠️ Erases all preferences, states, scheduled jobs and child devices, then reloads the driver defaults • Use after switching drivers, or when the device was not recognised by an older version']] // library marker kkossev.commonLib, line 91
        command 'ping', [[name:'📶 Test device connectivity and measure response time • Updates the RTT attribute with round-trip time in milliseconds']] // library marker kkossev.commonLib, line 92
        command 'refresh', [[name:"🔄 Query the device for current state and update the attributes. • ⚠️ Battery-powered 'sleepy' devices may not respond!"]] // library marker kkossev.commonLib, line 93

        // trap for Hubitat F2 bug // library marker kkossev.commonLib, line 95
        fingerprint profileId:'0104', endpointId:'F2', inClusters:'', outClusters:'', model:'unknown', manufacturer:'unknown', deviceJoinName: 'Zigbee device affected by Hubitat F2 bug' // library marker kkossev.commonLib, line 96

    preferences { // library marker kkossev.commonLib, line 98
        // txtEnable and logEnable moved to the custom driver settings - copy& paste there ... // library marker kkossev.commonLib, line 99
        //input name: 'txtEnable', type: 'bool', title: '<b>Enable descriptionText logging</b>', defaultValue: true, description: '<i>Enables command logging.' // library marker kkossev.commonLib, line 100
        //input name: 'logEnable', type: 'bool', title: '<b>Enable debug logging</b>', defaultValue: true, description: 'Turns on debug logging for 24 hours.' // library marker kkossev.commonLib, line 101

        if (device) { // library marker kkossev.commonLib, line 103
            input name: 'advancedOptions', type: 'bool', title: '<b>Advanced Options</b>', description: 'The advanced options should be already automatically set in an optimal way for your device...Click on the "Save and Close" button when toggling this option!', defaultValue: false // library marker kkossev.commonLib, line 104
            if (advancedOptions == true) { // library marker kkossev.commonLib, line 105
                input name: 'healthCheckMethod', type: 'enum', title: '<b>Healthcheck Method</b>', options: HealthcheckMethodOpts.options, defaultValue: HealthcheckMethodOpts.defaultValue, required: true, description: 'Method to check device online/offline status.' // library marker kkossev.commonLib, line 106
                input name: 'healthCheckInterval', type: 'enum', title: '<b>Healthcheck Interval</b>', options: HealthcheckIntervalOpts.options, defaultValue: HealthcheckIntervalOpts.defaultValue, required: true, description: 'How often the hub will check the device health.<br>3 consecutive failures will result in status "offline"' // library marker kkossev.commonLib, line 107
                input name: 'ignoreDuplicatedZigbeeMessages', type: 'bool', title: '<b>Ignore Duplicated Zigbee Messages</b>', defaultValue: false, description: 'Ignore identical Zigbee attribute reports received within short time periods to reduce log spam and redundant processing' // library marker kkossev.commonLib, line 108
                input name: 'traceEnable', type: 'bool', title: '<b>Enable trace logging</b>', defaultValue: false, description: 'Turns on detailed extra trace logging for 30 minutes.' // library marker kkossev.commonLib, line 109
            } // library marker kkossev.commonLib, line 110
        } // library marker kkossev.commonLib, line 111
    } // library marker kkossev.commonLib, line 112
} // library marker kkossev.commonLib, line 113

@Field static final Integer IGNORE_DUPLICATED_ZIGBEE_MESSAGES_TIMER = 1000  // 1 second // library marker kkossev.commonLib, line 115
@Field static final Integer DIGITAL_TIMER = 5000             // command was sent by this driver // library marker kkossev.commonLib, line 116
@Field static final Integer REFRESH_TIMER = 6000             // refresh time in miliseconds // library marker kkossev.commonLib, line 117
@Field static final Integer DEBOUNCING_TIMER = 300           // ignore switch events // library marker kkossev.commonLib, line 118
@Field static final Integer COMMAND_TIMEOUT = 10             // timeout time in seconds // library marker kkossev.commonLib, line 119
@Field static final Integer MAX_PING_MILISECONDS = 10000     // rtt more than 10 seconds will be ignored // library marker kkossev.commonLib, line 120
@Field static final String  UNKNOWN = 'UNKNOWN' // library marker kkossev.commonLib, line 121
@Field static final Integer DEFAULT_MIN_REPORTING_TIME = 10  // send the report event no more often than 10 seconds by default // library marker kkossev.commonLib, line 122
@Field static final Integer DEFAULT_MAX_REPORTING_TIME = 3600 // library marker kkossev.commonLib, line 123
@Field static final Integer PRESENCE_COUNT_THRESHOLD = 3     // missing 3 checks will set the device healthStatus to offline // library marker kkossev.commonLib, line 124
@Field static final int DELAY_MS = 200                       // Delay in between zigbee commands // library marker kkossev.commonLib, line 125
@Field static final Integer INFO_AUTO_CLEAR_PERIOD = 60      // automatically clear the Info attribute after 60 seconds // library marker kkossev.commonLib, line 126

@Field static final Map HealthcheckMethodOpts = [            // used by healthCheckMethod // library marker kkossev.commonLib, line 128
    defaultValue: 1, options: [0: 'Disabled', 1: 'Activity check', 2: 'Periodic polling'] // library marker kkossev.commonLib, line 129
] // library marker kkossev.commonLib, line 130
@Field static final Map HealthcheckIntervalOpts = [          // used by healthCheckInterval // library marker kkossev.commonLib, line 131
    defaultValue: 240, options: [2: 'Every 2 Mins', 10: 'Every 10 Mins', 30: 'Every 30 Mins', 60: 'Every 1 Hour', 240: 'Every 4 Hours', 720: 'Every 12 Hours'] // library marker kkossev.commonLib, line 132
] // library marker kkossev.commonLib, line 133

@Field static final Map ConfigureOpts = [ // library marker kkossev.commonLib, line 135
    '*** LOAD ALL DEFAULTS ***'  : [key:0, function: 'loadAllDefaults'], // library marker kkossev.commonLib, line 136
    'Configure the device'       : [key:2, function: 'configureNow'], // library marker kkossev.commonLib, line 137
    'Reset Statistics'           : [key:9, function: 'resetStatistics'], // library marker kkossev.commonLib, line 138
    'Delete All Preferences'     : [key:4, function: 'deleteAllSettings'], // library marker kkossev.commonLib, line 139
    'Delete All Current States'  : [key:5, function: 'deleteAllCurrentStates'], // library marker kkossev.commonLib, line 140
    'Delete All Scheduled Jobs'  : [key:6, function: 'deleteAllScheduledJobs'], // library marker kkossev.commonLib, line 141
    'Delete All State Variables' : [key:7, function: 'deleteAllStates'], // library marker kkossev.commonLib, line 142
    'Delete All Child Devices'   : [key:8, function: 'deleteAllChildDevices'] // library marker kkossev.commonLib, line 143
] // library marker kkossev.commonLib, line 144

public boolean isVirtual() { device.controllerType == null || device.controllerType == '' } // library marker kkossev.commonLib, line 146

/** // library marker kkossev.commonLib, line 148
 * Parse Zigbee message // library marker kkossev.commonLib, line 149
 * @param description Zigbee message in hex format // library marker kkossev.commonLib, line 150
 */ // library marker kkossev.commonLib, line 151
public void parse(final String description) { // library marker kkossev.commonLib, line 152

    Map stateCopy = state            // .clone() throws java.lang.CloneNotSupportedException in HE platform version 2.4.1.155 ! // library marker kkossev.commonLib, line 154
    checkDriverVersion(stateCopy)    // +1 ms // library marker kkossev.commonLib, line 155
    if (state.stats != null) { state.stats?.rxCtr= (state.stats?.rxCtr ?: 0) + 1 } else { state.stats = [:] }  // updateRxStats(state) // +1 ms // library marker kkossev.commonLib, line 156
    if (state.lastRx != null) { state.lastRx?.timeStamp = unix2formattedDate(now()) } else { state.lastRx = [:] } // library marker kkossev.commonLib, line 157
    unscheduleCommandTimeoutCheck(state) // library marker kkossev.commonLib, line 158
    setHealthStatusOnline(state)    // +2 ms // library marker kkossev.commonLib, line 159

    if (description?.startsWith('zone status')  || description?.startsWith('zone report')) { // library marker kkossev.commonLib, line 161
        logDebug "parse: zone status: $description" // library marker kkossev.commonLib, line 162
        if (this.respondsTo('customParseIasMessage')) { customParseIasMessage(description) } // library marker kkossev.commonLib, line 163
        else if (this.respondsTo('standardParseIasMessage')) { standardParseIasMessage(description) } // library marker kkossev.commonLib, line 164
        else if (this.respondsTo('parseIasMessage')) { parseIasMessage(description) } // library marker kkossev.commonLib, line 165
        else { logDebug "ignored IAS zone status (no IAS parser) description: $description" } // library marker kkossev.commonLib, line 166
        return // library marker kkossev.commonLib, line 167
    } // library marker kkossev.commonLib, line 168
    else if (description?.startsWith('enroll request')) { // library marker kkossev.commonLib, line 169
        logDebug "parse: enroll request: $description" // library marker kkossev.commonLib, line 170
        /* The Zone Enroll Request command is generated when a device embodying the Zone server cluster wishes to be  enrolled as an active  alarm device. It  must do this immediately it has joined the network  (during commissioning). */ // library marker kkossev.commonLib, line 171
        if (settings?.logEnable) { logInfo 'Sending IAS enroll response...' } // library marker kkossev.commonLib, line 172
        List<String> cmds = zigbee.enrollResponse() + zigbee.readAttribute(0x0500, 0x0000) // library marker kkossev.commonLib, line 173
        logDebug "enroll response: ${cmds}" // library marker kkossev.commonLib, line 174
        sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 175
        return // library marker kkossev.commonLib, line 176
    } // library marker kkossev.commonLib, line 177

    if (isTuyaE00xCluster(description) == true || otherTuyaOddities(description) == true) {     // +15 ms // library marker kkossev.commonLib, line 179
        return // library marker kkossev.commonLib, line 180
    } // library marker kkossev.commonLib, line 181
    final Map descMap = myParseDescriptionAsMap(description)    // +5 ms // library marker kkossev.commonLib, line 182

    if (!isChattyDeviceReport(descMap)) { logDebug "parse: descMap = ${descMap} description=${description }" } // library marker kkossev.commonLib, line 184
    if (isSpammyDeviceReport(descMap)) { return }  // +20 mS (both) // library marker kkossev.commonLib, line 185

    if (descMap.profileId == '0000') { // library marker kkossev.commonLib, line 187
        parseZdoClusters(descMap) // library marker kkossev.commonLib, line 188
        return // library marker kkossev.commonLib, line 189
    } // library marker kkossev.commonLib, line 190
    if (descMap.isClusterSpecific == false) { // library marker kkossev.commonLib, line 191
        parseGeneralCommandResponse(descMap) // library marker kkossev.commonLib, line 192
        return // library marker kkossev.commonLib, line 193
    } // library marker kkossev.commonLib, line 194
    // // library marker kkossev.commonLib, line 195
    if (standardAndCustomParseCluster(descMap, description)) { return } // library marker kkossev.commonLib, line 196
    // // library marker kkossev.commonLib, line 197
    switch (descMap.clusterInt as Integer) { // library marker kkossev.commonLib, line 198
        case 0x000C :  // special case : ZigUSB                                     // Aqara TVOC Air Monitor; Aqara Cube T1 Pro; // library marker kkossev.commonLib, line 199
            if (this.respondsTo('customParseAnalogInputClusterDescription')) { // library marker kkossev.commonLib, line 200
                customParseAnalogInputClusterDescription(descMap, description)                 // ZigUSB // library marker kkossev.commonLib, line 201
                descMap.remove('additionalAttrs')?.each { final Map map -> customParseAnalogInputClusterDescription(descMap + map, description) } // library marker kkossev.commonLib, line 202
            } // library marker kkossev.commonLib, line 203
            break // library marker kkossev.commonLib, line 204
        case 0x0300 :  // Patch - need refactoring of the standardParseColorControlCluster ! // library marker kkossev.commonLib, line 205
            if (this.respondsTo('standardParseColorControlCluster')) { // library marker kkossev.commonLib, line 206
                standardParseColorControlCluster(descMap, description) // library marker kkossev.commonLib, line 207
                descMap.remove('additionalAttrs')?.each { final Map map -> standardParseColorControlCluster(descMap + map, description) } // library marker kkossev.commonLib, line 208
            } // library marker kkossev.commonLib, line 209
            break // library marker kkossev.commonLib, line 210
        default: // library marker kkossev.commonLib, line 211
            if (settings.logEnable) { // library marker kkossev.commonLib, line 212
                // descMap.cluster is null for catchall messages - fall back to clusterId, or format clusterInt // library marker kkossev.commonLib, line 213
                String clusterHex = descMap.cluster ?: descMap.clusterId ?: zigbee.convertToHexString(descMap.clusterInt as Integer, 4) // library marker kkossev.commonLib, line 214
                logWarn "parse: zigbee received <b>unknown cluster:0x${clusterHex} (${descMap.clusterInt})</b> message (${descMap})" // library marker kkossev.commonLib, line 215
            } // library marker kkossev.commonLib, line 216
            break // library marker kkossev.commonLib, line 217
    } // library marker kkossev.commonLib, line 218
} // library marker kkossev.commonLib, line 219

@Field static final Map<Integer, String> ClustersMap = [ // library marker kkossev.commonLib, line 221
    0x0000: 'Basic',             0x0001: 'Power',            0x0003: 'Identify',         0x0004: 'Groups',           0x0005: 'Scenes',       0x0006: 'OnOff',           0x0007:'onOffConfiguration',      0x0008: 'LevelControl',  // library marker kkossev.commonLib, line 222
    0x000C: 'AnalogInput',       0x0012: 'MultistateInput',  0x0020: 'PollControl',      0x0102: 'WindowCovering',   0x0201: 'Thermostat',  0x0204: 'ThermostatConfig',/*0x0300: 'ColorControl',*/ // library marker kkossev.commonLib, line 223
    0x0400: 'Illuminance',       0x0402: 'Temperature',      0x0405: 'Humidity',         0x0406: 'Occupancy',        0x042A: 'Pm25',         0x0500: 'IAS',             0x0702: 'Metering', // library marker kkossev.commonLib, line 224
    0x0B04: 'ElectricalMeasure', 0xE001: 'E0001',            0xE002: 'E002',             0xEC03: 'EC03',             0xEF00: 'Tuya',         0xFC03: 'FC03',            0xFC11: 'FC11',            0xFC7E: 'AirQualityIndex', // Sensirion VOC index // library marker kkossev.commonLib, line 225
    0xFC80: 'FC80',              0xFC81: 'FC81',             0xFCC0: 'XiaomiFCC0',       0xED00: 'ED00' // library marker kkossev.commonLib, line 226
] // library marker kkossev.commonLib, line 227

// first try calling the custom parser, if not found, call the standard parser // library marker kkossev.commonLib, line 229
/* groovylint-disable-next-line UnusedMethodParameter */ // library marker kkossev.commonLib, line 230
boolean standardAndCustomParseCluster(Map descMap, final String description) { // library marker kkossev.commonLib, line 231
    Integer clusterInt = descMap.clusterInt as Integer // library marker kkossev.commonLib, line 232
    String  clusterName = ClustersMap[clusterInt] ?: UNKNOWN // library marker kkossev.commonLib, line 233
    // descMap.cluster is null for catchall messages - fall back to clusterId, or format clusterInt, so that the logs never show 'cluster:0xnull' // library marker kkossev.commonLib, line 234
    String  clusterHex = descMap.cluster ?: descMap.clusterId ?: zigbee.convertToHexString(clusterInt, 4) // library marker kkossev.commonLib, line 235
    if (clusterName == null || clusterName == UNKNOWN) { // library marker kkossev.commonLib, line 236
        logWarn "standardAndCustomParseCluster: zigbee received <b>unknown cluster:0x${clusterHex} (${clusterInt})</b> message (${descMap})" // library marker kkossev.commonLib, line 237
        return false // library marker kkossev.commonLib, line 238
    } // library marker kkossev.commonLib, line 239
    String customParser = "customParse${clusterName}Cluster" // library marker kkossev.commonLib, line 240
    // check if a custom parser is defined in the custom driver. If found there, the standard parser should  be called within that custom parser, if needed // library marker kkossev.commonLib, line 241
    if (this.respondsTo(customParser)) { // library marker kkossev.commonLib, line 242
        this."${customParser}"(descMap) // library marker kkossev.commonLib, line 243
        descMap.remove('additionalAttrs')?.each { final Map map -> this."${customParser}"(descMap + map) } // library marker kkossev.commonLib, line 244
        return true // library marker kkossev.commonLib, line 245
    } // library marker kkossev.commonLib, line 246
    String standardParser = "standardParse${clusterName}Cluster" // library marker kkossev.commonLib, line 247
    // if no custom parser is defined, try the standard parser (if exists), eventually defined in the included library file // library marker kkossev.commonLib, line 248
    if (this.respondsTo(standardParser)) { // library marker kkossev.commonLib, line 249
        this."${standardParser}"(descMap) // library marker kkossev.commonLib, line 250
        descMap.remove('additionalAttrs')?.each { final Map map -> this."${standardParser}"(descMap + map) } // library marker kkossev.commonLib, line 251
        return true // library marker kkossev.commonLib, line 252
    } // library marker kkossev.commonLib, line 253
    if (device?.getDataValue('model') != 'ZigUSB' && descMap.cluster != '0300') {    // patch! // library marker kkossev.commonLib, line 254
        logWarn "standardAndCustomParseCluster: <b>Missing</b> ${standardParser} or ${customParser} handler for <b>cluster:0x${clusterHex} (${clusterInt})</b> message (${descMap})" // library marker kkossev.commonLib, line 255
    } // library marker kkossev.commonLib, line 256
    return false // library marker kkossev.commonLib, line 257
} // library marker kkossev.commonLib, line 258

// not used - throws exception :  error groovy.lang.MissingPropertyException: No such property: rxCtr for class: java.lang.String on line 1568 (method parse) // library marker kkossev.commonLib, line 260
private static void updateRxStats(final Map state) { // library marker kkossev.commonLib, line 261
    if (state.stats != null) { state.stats['rxCtr'] = (state.stats['rxCtr'] ?: 0) + 1 } else { state.stats = [:] }  // +5ms // library marker kkossev.commonLib, line 262
} // library marker kkossev.commonLib, line 263

public boolean isChattyDeviceReport(final Map descMap)  {  // when @CompileStatis is slower? // library marker kkossev.commonLib, line 265
    if (_TRACE_ALL == true) { return false } // library marker kkossev.commonLib, line 266
    if (this.respondsTo('isSpammyDPsToNotTrace')) {  // defined in deviceProfileLib // library marker kkossev.commonLib, line 267
        return isSpammyDPsToNotTrace(descMap) // library marker kkossev.commonLib, line 268
    } // library marker kkossev.commonLib, line 269
    return false // library marker kkossev.commonLib, line 270
} // library marker kkossev.commonLib, line 271

public boolean isSpammyDeviceReport(final Map descMap) { // library marker kkossev.commonLib, line 273
    if (_TRACE_ALL == true) { return false } // library marker kkossev.commonLib, line 274
    if (this.respondsTo('isSpammyDPsToIgnore')) {   // defined in deviceProfileLib // library marker kkossev.commonLib, line 275
        return isSpammyDPsToIgnore(descMap) // library marker kkossev.commonLib, line 276
    } // library marker kkossev.commonLib, line 277
    return false // library marker kkossev.commonLib, line 278
} // library marker kkossev.commonLib, line 279

@Field static final Map<Integer, String> ZdoClusterEnum = [ // library marker kkossev.commonLib, line 281
    0x0002: 'Node Descriptor Request',  0x0005: 'Active Endpoints Request',   0x0006: 'Match Descriptor Request',  0x0022: 'Unbind Request',  0x0013: 'Device announce', 0x0034: 'Management Leave Request', // library marker kkossev.commonLib, line 282
    0x8002: 'Node Descriptor Response', 0x8004: 'Simple Descriptor Response', 0x8005: 'Active Endpoints Response', 0x801D: 'Extended Simple Descriptor Response', 0x801E: 'Extended Active Endpoint Response', // library marker kkossev.commonLib, line 283
    0x8021: 'Bind Response',            0x8022: 'Unbind Response',            0x8023: 'Bind Register Response',    0x8034: 'Management Leave Response' // library marker kkossev.commonLib, line 284
] // library marker kkossev.commonLib, line 285

// ZDO (Zigbee Data Object) Clusters Parsing // library marker kkossev.commonLib, line 287
private void parseZdoClusters(final Map descMap) { // library marker kkossev.commonLib, line 288
    if (state.stats == null) { state.stats = [:] } // library marker kkossev.commonLib, line 289
    final Integer clusterId = descMap.clusterInt as Integer // library marker kkossev.commonLib, line 290
    final String clusterName = ZdoClusterEnum[clusterId] ?: "UNKNOWN_CLUSTER (0x${descMap.clusterId})" // library marker kkossev.commonLib, line 291
    final String statusHex = ((List)descMap.data)[1] // library marker kkossev.commonLib, line 292
    final Integer statusCode = hexStrToUnsignedInt(statusHex) // library marker kkossev.commonLib, line 293
    final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${statusHex}" // library marker kkossev.commonLib, line 294
    final String clusterInfo = "${device.displayName} Received ZDO ${clusterName} (0x${descMap.clusterId}) status ${statusName}" // library marker kkossev.commonLib, line 295
    List<String> cmds = [] // library marker kkossev.commonLib, line 296
    switch (clusterId) { // library marker kkossev.commonLib, line 297
        case 0x0005 : // library marker kkossev.commonLib, line 298
            state.stats['activeEpRqCtr'] = (state.stats['activeEpRqCtr'] ?: 0) + 1 // library marker kkossev.commonLib, line 299
            if (settings?.logEnable) { log.debug "${clusterInfo}, data=${descMap.data} (Sequence Number:${descMap.data[0]}, data:${descMap.data})" } // library marker kkossev.commonLib, line 300
            // send the active endpoint response // library marker kkossev.commonLib, line 301
            cmds += ["he raw ${device.deviceNetworkId} 0 0 0x8005 {00 00 00 00 01 01} {0x0000}"] // library marker kkossev.commonLib, line 302
            sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 303
            break // library marker kkossev.commonLib, line 304
        case 0x0006 : // library marker kkossev.commonLib, line 305
            state.stats['matchDescCtr'] = (state.stats['matchDescCtr'] ?: 0) + 1 // library marker kkossev.commonLib, line 306
            if (settings?.logEnable) { log.debug "${clusterInfo}, data=${descMap.data} (Sequence Number:${descMap.data[0]}, Input cluster count:${descMap.data[5]} Input cluster: 0x${descMap.data[7] + descMap.data[6]})" } // library marker kkossev.commonLib, line 307
            cmds += ["he raw ${device.deviceNetworkId} 0 0 0x8006 {00 00 00 00 00} {0x0000}"] // library marker kkossev.commonLib, line 308
            sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 309
            break // library marker kkossev.commonLib, line 310
        case 0x0013 : // device announcement // library marker kkossev.commonLib, line 311
            state.stats['rejoinCtr'] = (state.stats['rejoinCtr'] ?: 0) + 1 // library marker kkossev.commonLib, line 312
            if (settings?.logEnable) { log.debug "${clusterInfo}, rejoinCtr= ${state.stats['rejoinCtr']}, data=${descMap.data} (Sequence Number:${descMap.data[0]}, Device network ID: ${descMap.data[2] + descMap.data[1]}, Capability Information: ${descMap.data[11]})" } // library marker kkossev.commonLib, line 313
            break // library marker kkossev.commonLib, line 314
        case 0x8004 : // simple descriptor response // library marker kkossev.commonLib, line 315
            if (settings?.logEnable) { log.debug "${clusterInfo}, data=${descMap.data} (Sequence Number:${descMap.data[0]}, status:${descMap.data[1]}, lenght:${hubitat.helper.HexUtils.hexStringToInt(descMap.data[4])}" } // library marker kkossev.commonLib, line 316
            if (this.respondsTo('parseSimpleDescriptorResponse')) { parseSimpleDescriptorResponse(descMap) } // library marker kkossev.commonLib, line 317
            break // library marker kkossev.commonLib, line 318
        case 0x8005 : // endpoint response // library marker kkossev.commonLib, line 319
            String endpointCount = descMap.data[4] // library marker kkossev.commonLib, line 320
            String endpointList = descMap.data[5] // library marker kkossev.commonLib, line 321
            if (settings?.logEnable) { log.debug "${clusterInfo}, (endpoint response) endpointCount = ${endpointCount}  endpointList = ${endpointList}" } // library marker kkossev.commonLib, line 322
            break // library marker kkossev.commonLib, line 323
        case 0x8021 : // bind response // library marker kkossev.commonLib, line 324
            if (settings?.logEnable) { log.debug "${clusterInfo}, data=${descMap.data} (Sequence Number:${descMap.data[0]}, Status: ${descMap.data[1] == '00' ? 'Success' : '<b>Failure</b>'})" } // library marker kkossev.commonLib, line 325
            break // library marker kkossev.commonLib, line 326
        case 0x0002 : // Node Descriptor Request // library marker kkossev.commonLib, line 327
        case 0x0036 : // Permit Joining Request // library marker kkossev.commonLib, line 328
        case 0x8022 : // unbind request // library marker kkossev.commonLib, line 329
        case 0x8034 : // leave response // library marker kkossev.commonLib, line 330
            if (settings?.logEnable) { log.debug "${device.displayName} Unprocessed ZDO command: cluster=${descMap.clusterId} command=${descMap.command} attrId=${descMap.attrId} value=${descMap.value} data=${descMap.data}" } // library marker kkossev.commonLib, line 331
            break // library marker kkossev.commonLib, line 332
        default : // library marker kkossev.commonLib, line 333
            if (settings?.logEnable) { log.warn "${device.displayName} Unprocessed ZDO command: cluster=${descMap.clusterId} command=${descMap.command} attrId=${descMap.attrId} value=${descMap.value} data=${descMap.data}" } // library marker kkossev.commonLib, line 334
            break // library marker kkossev.commonLib, line 335
    } // library marker kkossev.commonLib, line 336
    if (this.respondsTo('customParseZdoClusters')) { customParseZdoClusters(descMap) } // library marker kkossev.commonLib, line 337
} // library marker kkossev.commonLib, line 338

// Zigbee General Command Parsing // library marker kkossev.commonLib, line 340
private void parseGeneralCommandResponse(final Map descMap) { // library marker kkossev.commonLib, line 341
    final int commandId = hexStrToUnsignedInt(descMap.command) // library marker kkossev.commonLib, line 342
    switch (commandId) { // library marker kkossev.commonLib, line 343
        case 0x01: parseReadAttributeResponse(descMap); break // library marker kkossev.commonLib, line 344
        case 0x04: parseWriteAttributeResponse(descMap); break // library marker kkossev.commonLib, line 345
        case 0x07: parseConfigureResponse(descMap); break // library marker kkossev.commonLib, line 346
        case 0x09: parseReadReportingConfigResponse(descMap); break // library marker kkossev.commonLib, line 347
        case 0x0B: parseDefaultCommandResponse(descMap); break // library marker kkossev.commonLib, line 348
        default: // library marker kkossev.commonLib, line 349
            final String commandName = ZigbeeGeneralCommandEnum[commandId] ?: "UNKNOWN_COMMAND (0x${descMap.command})" // library marker kkossev.commonLib, line 350
            final String clusterName = clusterLookup(descMap.clusterInt) // library marker kkossev.commonLib, line 351
            final String status = descMap.data in List ? ((List)descMap.data).last() : descMap.data // library marker kkossev.commonLib, line 352
            final int statusCode = hexStrToUnsignedInt(status) // library marker kkossev.commonLib, line 353
            final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${status}" // library marker kkossev.commonLib, line 354
            if (statusCode > 0x00) { // library marker kkossev.commonLib, line 355
                log.warn "zigbee ${commandName} ${clusterName} error: ${statusName}" // library marker kkossev.commonLib, line 356
            } else if (settings.logEnable) { // library marker kkossev.commonLib, line 357
                log.trace "zigbee ${commandName} ${clusterName}: ${descMap.data}" // library marker kkossev.commonLib, line 358
            } // library marker kkossev.commonLib, line 359
            break // library marker kkossev.commonLib, line 360
    } // library marker kkossev.commonLib, line 361
} // library marker kkossev.commonLib, line 362

// Zigbee Read Attribute Response Parsing // library marker kkossev.commonLib, line 364
private void parseReadAttributeResponse(final Map descMap) { // library marker kkossev.commonLib, line 365
    final List<String> data = descMap.data as List<String> // library marker kkossev.commonLib, line 366
    final String attribute = data[1] + data[0] // library marker kkossev.commonLib, line 367
    final int statusCode = hexStrToUnsignedInt(data[2]) // library marker kkossev.commonLib, line 368
    final String status = ZigbeeStatusEnum[statusCode] ?: "0x${data}" // library marker kkossev.commonLib, line 369
    if (statusCode > 0x00) { // library marker kkossev.commonLib, line 370
        logWarn "zigbee read ${clusterLookup(descMap.clusterInt)} attribute 0x${attribute} error: ${status}" // library marker kkossev.commonLib, line 371
    } // library marker kkossev.commonLib, line 372
    else { // library marker kkossev.commonLib, line 373
        logDebug "zigbee read ${clusterLookup(descMap.clusterInt)} attribute 0x${attribute} response: ${status} ${data}" // library marker kkossev.commonLib, line 374
    } // library marker kkossev.commonLib, line 375
} // library marker kkossev.commonLib, line 376

// Zigbee Write Attribute Response Parsing // library marker kkossev.commonLib, line 378
private void parseWriteAttributeResponse(final Map descMap) { // library marker kkossev.commonLib, line 379
    final String data = descMap.data in List ? ((List)descMap.data).first() : descMap.data // library marker kkossev.commonLib, line 380
    final int statusCode = hexStrToUnsignedInt(data) // library marker kkossev.commonLib, line 381
    final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${data}" // library marker kkossev.commonLib, line 382
    if (statusCode > 0x00) { // library marker kkossev.commonLib, line 383
        logWarn "zigbee response write ${clusterLookup(descMap.clusterInt)} attribute error: ${statusName}" // library marker kkossev.commonLib, line 384
    } // library marker kkossev.commonLib, line 385
    else { // library marker kkossev.commonLib, line 386
        logDebug "zigbee response write ${clusterLookup(descMap.clusterInt)} attribute response: ${statusName}" // library marker kkossev.commonLib, line 387
    } // library marker kkossev.commonLib, line 388
} // library marker kkossev.commonLib, line 389

// Zigbee Configure Reporting Response Parsing  - command 0x07 // library marker kkossev.commonLib, line 391
private void parseConfigureResponse(final Map descMap) { // library marker kkossev.commonLib, line 392
    // TODO - parse the details of the configuration respose - cluster, min, max, delta ... // library marker kkossev.commonLib, line 393
    final String status = ((List)descMap.data).first() // library marker kkossev.commonLib, line 394
    final int statusCode = hexStrToUnsignedInt(status) // library marker kkossev.commonLib, line 395
    if (statusCode == 0x00 && settings.enableReporting != false) { // library marker kkossev.commonLib, line 396
        state.reportingEnabled = true // library marker kkossev.commonLib, line 397
    } // library marker kkossev.commonLib, line 398
    final String statusName = ZigbeeStatusEnum[statusCode] ?: "0x${status}" // library marker kkossev.commonLib, line 399
    if (statusCode > 0x00) { // library marker kkossev.commonLib, line 400
        log.warn "zigbee configure reporting error: ${statusName} ${descMap.data}" // library marker kkossev.commonLib, line 401
    } else { // library marker kkossev.commonLib, line 402
        logDebug "zigbee configure reporting response: ${statusName} ${descMap.data}" // library marker kkossev.commonLib, line 403
    } // library marker kkossev.commonLib, line 404
} // library marker kkossev.commonLib, line 405

// Parses the response of reading reporting configuration - command 0x09 // library marker kkossev.commonLib, line 407
private void parseReadReportingConfigResponse(final Map descMap) { // library marker kkossev.commonLib, line 408
    int status = zigbee.convertHexToInt(descMap.data[0])    // Status: Success (0x00) // library marker kkossev.commonLib, line 409
    //def attr = zigbee.convertHexToInt(descMap.data[3])*256 + zigbee.convertHexToInt(descMap.data[2])    // Attribute: OnOff (0x0000) // library marker kkossev.commonLib, line 410
    if (status == 0) { // library marker kkossev.commonLib, line 411
        //def dataType = zigbee.convertHexToInt(descMap.data[4])    // Data Type: Boolean (0x10) // library marker kkossev.commonLib, line 412
        int min = zigbee.convertHexToInt(descMap.data[6]) * 256 + zigbee.convertHexToInt(descMap.data[5]) // library marker kkossev.commonLib, line 413
        int max = zigbee.convertHexToInt(descMap.data[8] + descMap.data[7]) // library marker kkossev.commonLib, line 414
        int delta = 0 // library marker kkossev.commonLib, line 415
        if (descMap.data.size() >= 11) { // library marker kkossev.commonLib, line 416
            delta = zigbee.convertHexToInt(descMap.data[10] + descMap.data[9]) // library marker kkossev.commonLib, line 417
        } // library marker kkossev.commonLib, line 418
        else if (descMap.data.size() == 10) { // library marker kkossev.commonLib, line 419
            delta = zigbee.convertHexToInt(descMap.data[9])      // 1-byte reportable change (uint8/int8) // library marker kkossev.commonLib, line 420
        } // library marker kkossev.commonLib, line 421
        else { // library marker kkossev.commonLib, line 422
            logTrace "descMap.data.size = ${descMap.data.size()}" // library marker kkossev.commonLib, line 423
        } // library marker kkossev.commonLib, line 424
        logDebug "Received Read Reporting Configuration Response (0x09) for cluster:${descMap.clusterId} attribute:${descMap.data[3] + descMap.data[2]}, data=${descMap.data} (Status: ${descMap.data[0] == '00' ? 'Success' : '<b>Failure</b>'}) min=${min} max=${max} delta=${delta}" // library marker kkossev.commonLib, line 425
    } // library marker kkossev.commonLib, line 426
    else { // library marker kkossev.commonLib, line 427
        logWarn "<b>Not Found (0x8b)</b> Read Reporting Configuration Response for cluster:${descMap.clusterId} attribute:${descMap.data[3] + descMap.data[2]}, data=${descMap.data} (Status: ${descMap.data[0] == '00' ? 'Success' : '<b>Failure</b>'})" // library marker kkossev.commonLib, line 428
    } // library marker kkossev.commonLib, line 429
} // library marker kkossev.commonLib, line 430

private Boolean executeCustomHandler(String handlerName, Object handlerArgs) { // library marker kkossev.commonLib, line 432
    if (!this.respondsTo(handlerName)) { // library marker kkossev.commonLib, line 433
        logTrace "executeCustomHandler: function <b>${handlerName}</b> not found" // library marker kkossev.commonLib, line 434
        return false // library marker kkossev.commonLib, line 435
    } // library marker kkossev.commonLib, line 436
    // execute the customHandler function // library marker kkossev.commonLib, line 437
    Boolean result = false // library marker kkossev.commonLib, line 438
    try { // library marker kkossev.commonLib, line 439
        result = "$handlerName"(handlerArgs) // library marker kkossev.commonLib, line 440
    } // library marker kkossev.commonLib, line 441
    catch (e) { // library marker kkossev.commonLib, line 442
        logWarn "executeCustomHandler: Exception '${e}'caught while processing <b>$handlerName</b>(<b>$handlerArgs</b>) (val=${fncmd}))" // library marker kkossev.commonLib, line 443
        return false // library marker kkossev.commonLib, line 444
    } // library marker kkossev.commonLib, line 445
    //logDebug "customSetFunction result is ${fncmd}" // library marker kkossev.commonLib, line 446
    return result // library marker kkossev.commonLib, line 447
} // library marker kkossev.commonLib, line 448

// Zigbee Default Command Response Parsing // library marker kkossev.commonLib, line 450
private void parseDefaultCommandResponse(final Map descMap) { // library marker kkossev.commonLib, line 451
    final List<String> data = descMap.data as List<String> // library marker kkossev.commonLib, line 452
    final String commandId = data[0] // library marker kkossev.commonLib, line 453
    final int statusCode = hexStrToUnsignedInt(data[1]) // library marker kkossev.commonLib, line 454
    final String status = ZigbeeStatusEnum[statusCode] ?: "0x${data[1]}" // library marker kkossev.commonLib, line 455
    if (statusCode > 0x00) { // library marker kkossev.commonLib, line 456
        // Tuya EF00 devices answer every DP write (command 0x00) with a Default Response of 0x01 'Failure' // library marker kkossev.commonLib, line 457
        // regardless of the outcome - hub-verified 2026-08-24 on _TZE200_2aaelwxk (ZG-204ZM): a write that // library marker kkossev.commonLib, line 458
        // genuinely changed dp 102 from 30 to 60 was acknowledged with the same 'Failure'. Not worth a warning. // library marker kkossev.commonLib, line 459
        if (descMap.clusterInt == CLUSTER_TUYA && commandId == '00') { // library marker kkossev.commonLib, line 460
            logDebug "zigbee ${clusterLookup(descMap.clusterInt)} command 0x${commandId} response: ${status} (Tuya EF00 write - status byte is not meaningful)" // library marker kkossev.commonLib, line 461
        } // library marker kkossev.commonLib, line 462
        else { // library marker kkossev.commonLib, line 463
            logWarn "zigbee ${clusterLookup(descMap.clusterInt)} command 0x${commandId} error: ${status}" // library marker kkossev.commonLib, line 464
        } // library marker kkossev.commonLib, line 465
    } else { // library marker kkossev.commonLib, line 466
        logDebug "zigbee ${clusterLookup(descMap.clusterInt)} command 0x${commandId} response: ${status}" // library marker kkossev.commonLib, line 467
        // ZigUSB has its own interpretation of the Zigbee standards ... :( // library marker kkossev.commonLib, line 468
        if (this.respondsTo('customParseDefaultCommandResponse')) { // library marker kkossev.commonLib, line 469
            customParseDefaultCommandResponse(descMap) // library marker kkossev.commonLib, line 470
        } // library marker kkossev.commonLib, line 471
    } // library marker kkossev.commonLib, line 472
} // library marker kkossev.commonLib, line 473

// Zigbee Attribute IDs // library marker kkossev.commonLib, line 475
@Field static final int ATTRIBUTE_READING_INFO_SET = 0x0000 // library marker kkossev.commonLib, line 476
@Field static final int FIRMWARE_VERSION_ID = 0x4000 // library marker kkossev.commonLib, line 477
@Field static final int PING_ATTR_ID = 0x01 // library marker kkossev.commonLib, line 478

@Field static final Map<Integer, String> ZigbeeStatusEnum = [ // library marker kkossev.commonLib, line 480
    0x00: 'Success', 0x01: 'Failure', 0x02: 'Not Authorized', 0x80: 'Malformed Command', 0x81: 'Unsupported COMMAND', 0x85: 'Invalid Field', 0x86: 'Unsupported Attribute', 0x87: 'Invalid Value', 0x88: 'Read Only', // library marker kkossev.commonLib, line 481
    0x89: 'Insufficient Space', 0x8A: 'Duplicate Exists', 0x8B: 'Not Found', 0x8C: 'Unreportable Attribute', 0x8D: 'Invalid Data Type', 0x8E: 'Invalid Selector', 0x94: 'Time out', 0x9A: 'Notification Pending', 0xC3: 'Unsupported Cluster' // library marker kkossev.commonLib, line 482
] // library marker kkossev.commonLib, line 483

@Field static final Map<Integer, String> ZigbeeGeneralCommandEnum = [ // library marker kkossev.commonLib, line 485
    0x00: 'Read Attributes', 0x01: 'Read Attributes Response', 0x02: 'Write Attributes', 0x03: 'Write Attributes Undivided', 0x04: 'Write Attributes Response', 0x05: 'Write Attributes No Response', 0x06: 'Configure Reporting', // library marker kkossev.commonLib, line 486
    0x07: 'Configure Reporting Response', 0x08: 'Read Reporting Configuration', 0x09: 'Read Reporting Configuration Response', 0x0A: 'Report Attributes', 0x0B: 'Default Response', 0x0C: 'Discover Attributes', 0x0D: 'Discover Attributes Response', // library marker kkossev.commonLib, line 487
    0x0E: 'Read Attributes Structured', 0x0F: 'Write Attributes Structured', 0x10: 'Write Attributes Structured Response', 0x11: 'Discover Commands Received', 0x12: 'Discover Commands Received Response', 0x13: 'Discover Commands Generated', // library marker kkossev.commonLib, line 488
    0x14: 'Discover Commands Generated Response', 0x15: 'Discover Attributes Extended', 0x16: 'Discover Attributes Extended Response' // library marker kkossev.commonLib, line 489
] // library marker kkossev.commonLib, line 490

@Field static final int ROLLING_AVERAGE_N = 10 // library marker kkossev.commonLib, line 492
private BigDecimal approxRollingAverage(BigDecimal avgPar, BigDecimal newSample) { // library marker kkossev.commonLib, line 493
    BigDecimal avg = avgPar // library marker kkossev.commonLib, line 494
    if (avg == null || avg == 0) { avg = newSample } // library marker kkossev.commonLib, line 495
    avg -= avg / ROLLING_AVERAGE_N // library marker kkossev.commonLib, line 496
    avg += newSample / ROLLING_AVERAGE_N // library marker kkossev.commonLib, line 497
    return avg // library marker kkossev.commonLib, line 498
} // library marker kkossev.commonLib, line 499

private void handlePingResponse() { // library marker kkossev.commonLib, line 501
    Long now = new Date().getTime() // library marker kkossev.commonLib, line 502
    if (state.lastRx == null) { state.lastRx = [:] } // library marker kkossev.commonLib, line 503
    state.lastRx['checkInTime'] = now // library marker kkossev.commonLib, line 504

    int timeRunning = now.toInteger() - (state.lastTx['pingTime'] ?: '0').toInteger() // library marker kkossev.commonLib, line 506
    if (timeRunning > 0 && timeRunning < MAX_PING_MILISECONDS) { // library marker kkossev.commonLib, line 507
        state.stats['pingsOK'] = (state.stats['pingsOK'] ?: 0) + 1 // library marker kkossev.commonLib, line 508
        if (timeRunning < safeToInt((state.stats['pingsMin'] ?: '9999'))) { state.stats['pingsMin'] = timeRunning } // library marker kkossev.commonLib, line 509
        if (timeRunning > safeToInt((state.stats['pingsMax'] ?: '0')))   { state.stats['pingsMax'] = timeRunning } // library marker kkossev.commonLib, line 510
        state.stats['pingsAvg'] = approxRollingAverage(safeToDouble(state.stats['pingsAvg']), safeToDouble(timeRunning)) as int // library marker kkossev.commonLib, line 511
        sendRttEvent() // library marker kkossev.commonLib, line 512
    } // library marker kkossev.commonLib, line 513
    else { // library marker kkossev.commonLib, line 514
        logWarn "unexpected ping timeRunning=${timeRunning} " // library marker kkossev.commonLib, line 515
    } // library marker kkossev.commonLib, line 516
    state.states['isPing'] = false // library marker kkossev.commonLib, line 517
} // library marker kkossev.commonLib, line 518

/* // library marker kkossev.commonLib, line 520
 * ----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 521
 * Standard clusters reporting handlers // library marker kkossev.commonLib, line 522
 * ----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 523
*/ // library marker kkossev.commonLib, line 524
@Field static final Map powerSourceOpts =  [ defaultValue: 0, options: [0: 'unknown', 1: 'mains', 2: 'mains', 3: 'battery', 4: 'dc', 5: 'emergency mains', 6: 'emergency mains']] // library marker kkossev.commonLib, line 525

// Zigbee Basic Cluster Parsing  0x0000 - called from the main parse method // library marker kkossev.commonLib, line 527
private void standardParseBasicCluster(final Map descMap) { // library marker kkossev.commonLib, line 528
    Long now = new Date().getTime() // library marker kkossev.commonLib, line 529
    if (state.lastRx == null) { state.lastRx = [:] } // library marker kkossev.commonLib, line 530
    state.lastRx['checkInTime'] = now // library marker kkossev.commonLib, line 531
    boolean isPing = state.states?.isPing ?: false // library marker kkossev.commonLib, line 532
    switch (descMap.attrInt as Integer) { // library marker kkossev.commonLib, line 533
        case 0x0000: // library marker kkossev.commonLib, line 534
            logDebug "Basic cluster: ZCLVersion = ${descMap?.value}" // library marker kkossev.commonLib, line 535
            break // library marker kkossev.commonLib, line 536
        case PING_ATTR_ID: // 0x01 - Using 0x01 read as a simple ping/pong mechanism // library marker kkossev.commonLib, line 537
            if (isPing) { // library marker kkossev.commonLib, line 538
                handlePingResponse() // library marker kkossev.commonLib, line 539
            } // library marker kkossev.commonLib, line 540
            else { // library marker kkossev.commonLib, line 541
                logTrace "Tuya check-in message (attribute ${descMap.attrId} reported: ${descMap.value})" // library marker kkossev.commonLib, line 542
            } // library marker kkossev.commonLib, line 543
            break // library marker kkossev.commonLib, line 544
        case 0x0004: // library marker kkossev.commonLib, line 545
            logDebug "received device manufacturer ${descMap?.value}" // library marker kkossev.commonLib, line 546
            // received device manufacturer IKEA of Sweden // library marker kkossev.commonLib, line 547
            String manufacturer = device.getDataValue('manufacturer') // library marker kkossev.commonLib, line 548
            if ((manufacturer == null || manufacturer == 'unknown') && (descMap?.value != null)) { // library marker kkossev.commonLib, line 549
                logWarn "updating device manufacturer from ${manufacturer} to ${descMap?.value}" // library marker kkossev.commonLib, line 550
                device.updateDataValue('manufacturer', descMap?.value) // library marker kkossev.commonLib, line 551
            } // library marker kkossev.commonLib, line 552
            break // library marker kkossev.commonLib, line 553
        case 0x0005: // library marker kkossev.commonLib, line 554
            if (isPing) { // library marker kkossev.commonLib, line 555
                handlePingResponse() // library marker kkossev.commonLib, line 556
            } // library marker kkossev.commonLib, line 557
            else { // library marker kkossev.commonLib, line 558
                logDebug "received device model ${descMap?.value}" // library marker kkossev.commonLib, line 559
                // received device model Remote Control N2 // library marker kkossev.commonLib, line 560
                String model = device.getDataValue('model') // library marker kkossev.commonLib, line 561
                if ((model == null || model == 'unknown') && (descMap?.value != null)) { // library marker kkossev.commonLib, line 562
                    logWarn "updating device model from ${model} to ${descMap?.value}" // library marker kkossev.commonLib, line 563
                    device.updateDataValue('model', descMap?.value) // library marker kkossev.commonLib, line 564
                } // library marker kkossev.commonLib, line 565
            } // library marker kkossev.commonLib, line 566
            break // library marker kkossev.commonLib, line 567
        case 0x0007: // library marker kkossev.commonLib, line 568
            String powerSourceReported = powerSourceOpts.options[descMap?.value as int] // library marker kkossev.commonLib, line 569
            logDebug "received Power source <b>${powerSourceReported}</b> (${descMap?.value})" // library marker kkossev.commonLib, line 570
            String currentPowerSource = device.getDataValue('powerSource') // library marker kkossev.commonLib, line 571
            if (currentPowerSource == null || currentPowerSource == 'unknown') { // library marker kkossev.commonLib, line 572
                logInfo "updating device powerSource from ${currentPowerSource} to ${powerSourceReported}" // library marker kkossev.commonLib, line 573
                sendEvent(name: 'powerSource', value: powerSourceReported, type: 'physical') // library marker kkossev.commonLib, line 574
            } // library marker kkossev.commonLib, line 575
            break // library marker kkossev.commonLib, line 576
        case 0xFFDF: // library marker kkossev.commonLib, line 577
            logDebug "Tuya check-in (Cluster Revision=${descMap?.value})" // library marker kkossev.commonLib, line 578
            break // library marker kkossev.commonLib, line 579
        case 0xFFE2: // library marker kkossev.commonLib, line 580
            logDebug "Tuya check-in (AppVersion=${descMap?.value})" // library marker kkossev.commonLib, line 581
            break // library marker kkossev.commonLib, line 582
        case [0xFFE0, 0xFFE1, 0xFFE3, 0xFFE4] : // library marker kkossev.commonLib, line 583
            logTrace "Tuya attribute ${descMap?.attrId} value=${descMap?.value}" // library marker kkossev.commonLib, line 584
            break // library marker kkossev.commonLib, line 585
        case 0xFFFE: // library marker kkossev.commonLib, line 586
            logTrace "Tuya attributeReportingStatus (attribute FFFE) value=${descMap?.value}" // library marker kkossev.commonLib, line 587
            break // library marker kkossev.commonLib, line 588
        case FIRMWARE_VERSION_ID:    // 0x4000 // library marker kkossev.commonLib, line 589
            final String version = descMap.value ?: 'unknown' // library marker kkossev.commonLib, line 590
            logInfo "device firmware version is ${version}" // library marker kkossev.commonLib, line 591
            updateDataValue('softwareBuild', version) // library marker kkossev.commonLib, line 592
            break // library marker kkossev.commonLib, line 593
        default: // library marker kkossev.commonLib, line 594
            logDebug "zigbee received unknown Basic cluster attribute 0x${descMap.attrId} (value ${descMap.value})" // library marker kkossev.commonLib, line 595
            break // library marker kkossev.commonLib, line 596
    } // library marker kkossev.commonLib, line 597
} // library marker kkossev.commonLib, line 598

private void standardParsePollControlCluster(final Map descMap) { // library marker kkossev.commonLib, line 600
    switch (descMap.attrInt as Integer) { // library marker kkossev.commonLib, line 601
        case 0x0000: logDebug "PollControl cluster: CheckInInterval = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 602
        case 0x0001: logDebug "PollControl cluster: LongPollInterval = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 603
        case 0x0002: logDebug "PollControl cluster: ShortPollInterval = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 604
        case 0x0003: logDebug "PollControl cluster: FastPollTimeout = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 605
        case 0x0004: logDebug "PollControl cluster: CheckInIntervalMin = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 606
        case 0x0005: logDebug "PollControl cluster: LongPollIntervalMin = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 607
        case 0x0006: logDebug "PollControl cluster: FastPollTimeoutMax = ${descMap?.value}" ; break // library marker kkossev.commonLib, line 608
        default: logDebug "zigbee received unknown PollControl cluster attribute 0x${descMap.attrId} (value ${descMap.value})" ; break // library marker kkossev.commonLib, line 609
    } // library marker kkossev.commonLib, line 610
} // library marker kkossev.commonLib, line 611

public void clearIsDigital()        { state.states['isDigital'] = false } // library marker kkossev.commonLib, line 613
void switchDebouncingClear() { state.states['debounce']  = false } // library marker kkossev.commonLib, line 614
void isRefreshRequestClear() { state.states['isRefresh'] = false } // library marker kkossev.commonLib, line 615

Map myParseDescriptionAsMap(String description) { // library marker kkossev.commonLib, line 617
    Map descMap = [:] // library marker kkossev.commonLib, line 618
    try { // library marker kkossev.commonLib, line 619
        descMap = zigbee.parseDescriptionAsMap(description) // library marker kkossev.commonLib, line 620
    } // library marker kkossev.commonLib, line 621
    catch (e1) { // library marker kkossev.commonLib, line 622
        logWarn "exception ${e1} caught while parseDescriptionAsMap <b>myParseDescriptionAsMap</b> description:  ${description}" // library marker kkossev.commonLib, line 623
        // try alternative custom parsing // library marker kkossev.commonLib, line 624
        descMap = [:] // library marker kkossev.commonLib, line 625
        try { // library marker kkossev.commonLib, line 626
            descMap += description.replaceAll('\\[|\\]', '').split(',').collectEntries { entry -> // library marker kkossev.commonLib, line 627
                List<String> pair = entry.split(':') // library marker kkossev.commonLib, line 628
                [(pair.first().trim()): pair.last().trim()] // library marker kkossev.commonLib, line 629
            } // library marker kkossev.commonLib, line 630
        } // library marker kkossev.commonLib, line 631
        catch (e2) { // library marker kkossev.commonLib, line 632
            logWarn "exception ${e2} caught while parsing using an alternative method <b>myParseDescriptionAsMap</b> description:  ${description}" // library marker kkossev.commonLib, line 633
            return [:] // library marker kkossev.commonLib, line 634
        } // library marker kkossev.commonLib, line 635
        logDebug "alternative method parsing success: descMap=${descMap}" // library marker kkossev.commonLib, line 636
    } // library marker kkossev.commonLib, line 637
    return descMap // library marker kkossev.commonLib, line 638
} // library marker kkossev.commonLib, line 639

// return true if the messages is processed here, and further processing in the main parse method should be cancelled ! // library marker kkossev.commonLib, line 641
// return false if the cluster is not a Tuya cluster // library marker kkossev.commonLib, line 642
private boolean isTuyaE00xCluster(String description) { // library marker kkossev.commonLib, line 643
    if (description == null || !(description.indexOf('cluster: E000') >= 0 || description.indexOf('cluster: E001') >= 0)) { // library marker kkossev.commonLib, line 644
        return false // library marker kkossev.commonLib, line 645
    } // library marker kkossev.commonLib, line 646
    // try to parse ... // library marker kkossev.commonLib, line 647
    //logDebug "Tuya cluster: E000 or E001 - try to parse it..." // library marker kkossev.commonLib, line 648
    Map descMap = [:] // library marker kkossev.commonLib, line 649
    try { // library marker kkossev.commonLib, line 650
        descMap = zigbee.parseDescriptionAsMap(description) // library marker kkossev.commonLib, line 651
        logDebug "TuyaE00xCluster Desc Map: ${descMap}" // library marker kkossev.commonLib, line 652
    } // library marker kkossev.commonLib, line 653
    catch (e) { // library marker kkossev.commonLib, line 654
        logDebug "<b>exception</b> caught while parsing description:  ${description}" // library marker kkossev.commonLib, line 655
        logDebug "TuyaE00xCluster Desc Map: ${descMap}" // library marker kkossev.commonLib, line 656
        // cluster E001 is the one that is generating exceptions... // library marker kkossev.commonLib, line 657
        return true // library marker kkossev.commonLib, line 658
    } // library marker kkossev.commonLib, line 659

    if (descMap.cluster == 'E000' && descMap.attrId in ['D001', 'D002', 'D003']) { // library marker kkossev.commonLib, line 661
        logDebug "Tuya Specific cluster ${descMap.cluster} attribute ${descMap.attrId} value is ${descMap.value}" // library marker kkossev.commonLib, line 662
    } // library marker kkossev.commonLib, line 663
    else if (descMap.cluster == 'E001' && descMap.attrId == 'D010') { // library marker kkossev.commonLib, line 664
        if (settings?.logEnable) { logInfo "power on behavior is <b>${powerOnBehaviourOptions[safeToInt(descMap.value).toString()]}</b> (${descMap.value})" } // library marker kkossev.commonLib, line 665
    } // library marker kkossev.commonLib, line 666
    else if (descMap.cluster == 'E001' && descMap.attrId == 'D030') { // library marker kkossev.commonLib, line 667
        if (settings?.logEnable) { logInfo "swith type is <b>${switchTypeOptions[safeToInt(descMap.value).toString()]}</b> (${descMap.value})" } // library marker kkossev.commonLib, line 668
    } // library marker kkossev.commonLib, line 669
    else { // library marker kkossev.commonLib, line 670
        logDebug "<b>unprocessed</b> TuyaE00xCluster Desc Map: $descMap" // library marker kkossev.commonLib, line 671
        return false // library marker kkossev.commonLib, line 672
    } // library marker kkossev.commonLib, line 673
    return true    // processed // library marker kkossev.commonLib, line 674
} // library marker kkossev.commonLib, line 675

// return true if processed here, and further processing in the main parse method should be cancelled ! // library marker kkossev.commonLib, line 677
private boolean otherTuyaOddities(final String description) { // library marker kkossev.commonLib, line 678
  /* // library marker kkossev.commonLib, line 679
    if (description.indexOf('cluster: 0000') >= 0 && description.indexOf('attrId: 0004') >= 0) { // library marker kkossev.commonLib, line 680
        if (logEnable) log.debug "${device.displayName} skipping Tuya parse of  cluster 0 attrId 4"             // parseDescriptionAsMap throws exception when processing Tuya cluster 0 attrId 4 // library marker kkossev.commonLib, line 681
        return true // library marker kkossev.commonLib, line 682
    } // library marker kkossev.commonLib, line 683
*/ // library marker kkossev.commonLib, line 684
    Map descMap = [:] // library marker kkossev.commonLib, line 685
    try { // library marker kkossev.commonLib, line 686
        descMap = zigbee.parseDescriptionAsMap(description) // library marker kkossev.commonLib, line 687
    } // library marker kkossev.commonLib, line 688
    catch (e1) { // library marker kkossev.commonLib, line 689
        logWarn "exception ${e1} caught while parseDescriptionAsMap <b>otherTuyaOddities</b> description:  ${description}" // library marker kkossev.commonLib, line 690
        // try alternative custom parsing // library marker kkossev.commonLib, line 691
        descMap = [:] // library marker kkossev.commonLib, line 692
        try { // library marker kkossev.commonLib, line 693
            descMap += description.replaceAll('\\[|\\]', '').split(',').collectEntries { entry -> // library marker kkossev.commonLib, line 694
                List<String> pair = entry.split(':') // library marker kkossev.commonLib, line 695
                [(pair.first().trim()): pair.last().trim()] // library marker kkossev.commonLib, line 696
            } // library marker kkossev.commonLib, line 697
        } // library marker kkossev.commonLib, line 698
        catch (e2) { // library marker kkossev.commonLib, line 699
            logWarn "exception ${e2} caught while parsing using an alternative method <b>otherTuyaOddities</b> description:  ${description}" // library marker kkossev.commonLib, line 700
            return true // library marker kkossev.commonLib, line 701
        } // library marker kkossev.commonLib, line 702
        logDebug "alternative method parsing success: descMap=${descMap}" // library marker kkossev.commonLib, line 703
    } // library marker kkossev.commonLib, line 704
    //if (logEnable) {log.trace "${device.displayName} Checking Tuya Oddities Desc Map: $descMap"} // library marker kkossev.commonLib, line 705
    if (descMap.attrId == null) { // library marker kkossev.commonLib, line 706
        //logDebug "otherTuyaOddities: descMap = ${descMap}" // library marker kkossev.commonLib, line 707
        //if (logEnable) log.trace "${device.displayName} otherTuyaOddities - Cluster ${descMap.clusterId} NO ATTRIBUTE, skipping" // library marker kkossev.commonLib, line 708
        return false // library marker kkossev.commonLib, line 709
    } // library marker kkossev.commonLib, line 710
    boolean bWasAtLeastOneAttributeProcessed = false // library marker kkossev.commonLib, line 711
    boolean bWasThereAnyStandardAttribite = false // library marker kkossev.commonLib, line 712
    // attribute report received // library marker kkossev.commonLib, line 713
    List attrData = [[cluster: descMap.cluster ,attrId: descMap.attrId, value: descMap.value, status: descMap.status]] // library marker kkossev.commonLib, line 714
    descMap.additionalAttrs.each { // library marker kkossev.commonLib, line 715
        attrData << [cluster: descMap.cluster, attrId: it.attrId, value: it.value, status: it.status] // library marker kkossev.commonLib, line 716
    } // library marker kkossev.commonLib, line 717
    attrData.each { // library marker kkossev.commonLib, line 718
        if (it.status == '86') { // library marker kkossev.commonLib, line 719
            logWarn "Tuya Cluster ${descMap.cluster} unsupported attrId ${it.attrId}" // library marker kkossev.commonLib, line 720
        // TODO - skip parsing? // library marker kkossev.commonLib, line 721
        } // library marker kkossev.commonLib, line 722
        switch (it.cluster) { // library marker kkossev.commonLib, line 723
            case '0000' : // library marker kkossev.commonLib, line 724
                if (it.attrId in ['FFE0', 'FFE1', 'FFE2', 'FFE4']) { // library marker kkossev.commonLib, line 725
                    logTrace "Cluster ${descMap.cluster} Tuya specific attrId ${it.attrId} value ${it.value})" // library marker kkossev.commonLib, line 726
                    bWasAtLeastOneAttributeProcessed = true // library marker kkossev.commonLib, line 727
                } // library marker kkossev.commonLib, line 728
                else if (it.attrId in ['FFFE', 'FFDF']) { // library marker kkossev.commonLib, line 729
                    logTrace "Cluster ${descMap.cluster} Tuya specific attrId ${it.attrId} value ${it.value})" // library marker kkossev.commonLib, line 730
                    bWasAtLeastOneAttributeProcessed = true // library marker kkossev.commonLib, line 731
                } // library marker kkossev.commonLib, line 732
                else { // library marker kkossev.commonLib, line 733
                    //logDebug "otherTuyaOddities? - Cluster ${descMap.cluster} attrId ${it.attrId} value ${it.value}) N/A, skipping" // library marker kkossev.commonLib, line 734
                    bWasThereAnyStandardAttribite = true // library marker kkossev.commonLib, line 735
                } // library marker kkossev.commonLib, line 736
                break // library marker kkossev.commonLib, line 737
            default : // library marker kkossev.commonLib, line 738
                //if (logEnable) log.trace "${device.displayName} otherTuyaOddities - Cluster ${it.cluster} N/A, skipping" // library marker kkossev.commonLib, line 739
                break // library marker kkossev.commonLib, line 740
        } // switch // library marker kkossev.commonLib, line 741
    } // for each attribute // library marker kkossev.commonLib, line 742
    return bWasAtLeastOneAttributeProcessed && !bWasThereAnyStandardAttribite // library marker kkossev.commonLib, line 743
} // library marker kkossev.commonLib, line 744

public String intTo16bitUnsignedHex(int value) { // library marker kkossev.commonLib, line 746
    String hexStr = zigbee.convertToHexString(value.toInteger(), 4) // library marker kkossev.commonLib, line 747
    return new String(hexStr.substring(2, 4) + hexStr.substring(0, 2)) // library marker kkossev.commonLib, line 748
} // library marker kkossev.commonLib, line 749

public String intTo8bitUnsignedHex(int value) { // library marker kkossev.commonLib, line 751
    return zigbee.convertToHexString(value.toInteger(), 2) // library marker kkossev.commonLib, line 752
} // library marker kkossev.commonLib, line 753

/* // library marker kkossev.commonLib, line 755
 * ----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 756
 * Tuya cluster EF00 specific code // library marker kkossev.commonLib, line 757
 * ----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 758
*/ // library marker kkossev.commonLib, line 759
private static int getCLUSTER_TUYA()       { 0xEF00 } // library marker kkossev.commonLib, line 760
private static int getSETDATA()            { 0x00 } // library marker kkossev.commonLib, line 761
private static int getSETTIME()            { 0x24 } // library marker kkossev.commonLib, line 762

// Tuya Commands // library marker kkossev.commonLib, line 764
private static int getTUYA_REQUEST()       { 0x00 } // library marker kkossev.commonLib, line 765
private static int getTUYA_REPORTING()     { 0x01 } // library marker kkossev.commonLib, line 766
private static int getTUYA_QUERY()         { 0x02 } // library marker kkossev.commonLib, line 767
private static int getTUYA_STATUS_SEARCH() { 0x06 } // library marker kkossev.commonLib, line 768
private static int getTUYA_TIME_SYNCHRONISATION() { 0x24 } // library marker kkossev.commonLib, line 769

// tuya DP type // library marker kkossev.commonLib, line 771
private static String getDP_TYPE_RAW()        { '01' }    // [ bytes ] // library marker kkossev.commonLib, line 772
private static String getDP_TYPE_BOOL()       { '01' }    // [ 0/1 ] // library marker kkossev.commonLib, line 773
private static String getDP_TYPE_VALUE()      { '02' }    // [ 4 byte value ] // library marker kkossev.commonLib, line 774
private static String getDP_TYPE_STRING()     { '03' }    // [ N byte string ] // library marker kkossev.commonLib, line 775
private static String getDP_TYPE_ENUM()       { '04' }    // [ 0-255 ] // library marker kkossev.commonLib, line 776
private static String getDP_TYPE_BITMAP()     { '05' }    // [ 1,2,4 bytes ] as bits // library marker kkossev.commonLib, line 777

private void syncTuyaDateTime() { // library marker kkossev.commonLib, line 779
    // The data format for time synchronization, including standard timestamps and local timestamps. Standard timestamp (4 bytes)    local timestamp (4 bytes) Time synchronization data format: The standard timestamp is the total number of seconds from 00:00:00 on January 01, 1970 GMT to the present. // library marker kkossev.commonLib, line 780
    // For example, local timestamp = standard timestamp + number of seconds between standard time and local time (including time zone and daylight saving time).  // Y2K = 946684800 // library marker kkossev.commonLib, line 781
    long offset = 0 // library marker kkossev.commonLib, line 782
    int offsetHours = 0 // library marker kkossev.commonLib, line 783
    Calendar cal = Calendar.getInstance()    //it return same time as new Date() // library marker kkossev.commonLib, line 784
    int hour = cal.get(Calendar.HOUR_OF_DAY) // library marker kkossev.commonLib, line 785
    try { // library marker kkossev.commonLib, line 786
        offset = location.getTimeZone().getOffset(new Date().getTime()) // library marker kkossev.commonLib, line 787
        offsetHours = (offset / 3600000) as int // library marker kkossev.commonLib, line 788
        logDebug "timezone offset of current location is ${offset} (${offsetHours} hours), current hour is ${hour} h" // library marker kkossev.commonLib, line 789
    } catch (e) { // library marker kkossev.commonLib, line 790
        log.error "${device.displayName} cannot resolve current location. please set location in Hubitat location setting. Setting timezone offset to zero" // library marker kkossev.commonLib, line 791
    } // library marker kkossev.commonLib, line 792
    // // library marker kkossev.commonLib, line 793
    List<String> cmds = zigbee.command(CLUSTER_TUYA, SETTIME, '0008' + zigbee.convertToHexString((int)(now() / 1000), 8) + zigbee.convertToHexString((int)((now() + offset) / 1000), 8)) // library marker kkossev.commonLib, line 794
    sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 795
    logDebug "Tuya device time synchronized to ${unix2formattedDate(now())} (${cmds})" // library marker kkossev.commonLib, line 796
} // library marker kkossev.commonLib, line 797

// called from the main parse method when the cluster is 0xEF00 and no custom handler is defined // library marker kkossev.commonLib, line 799
public void standardParseTuyaCluster(final Map descMap) { // library marker kkossev.commonLib, line 800
    if (descMap?.clusterInt == CLUSTER_TUYA && descMap?.command == '24') {        //getSETTIME // library marker kkossev.commonLib, line 801
        syncTuyaDateTime() // library marker kkossev.commonLib, line 802
    } // library marker kkossev.commonLib, line 803
    else if (descMap?.clusterInt == CLUSTER_TUYA && descMap?.command == '0B') {    // ZCL Command Default Response // library marker kkossev.commonLib, line 804
        String clusterCmd = descMap?.data[0] // library marker kkossev.commonLib, line 805
        String status = descMap?.data[1] // library marker kkossev.commonLib, line 806
        logDebug "device has received Tuya cluster ZCL command 0x${clusterCmd} response 0x${status} data = ${descMap?.data}" // library marker kkossev.commonLib, line 807
        if (status != '00') { // library marker kkossev.commonLib, line 808
            logWarn "ATTENTION! manufacturer = ${device.getDataValue('manufacturer')} unsupported Tuya cluster ZCL command 0x${clusterCmd} response 0x${status} data = ${descMap?.data} !!!" // library marker kkossev.commonLib, line 809
        } // library marker kkossev.commonLib, line 810
    } // library marker kkossev.commonLib, line 811
    else if ((descMap?.clusterInt == CLUSTER_TUYA) && (descMap?.command == '01' || descMap?.command == '02' || descMap?.command == '05' || descMap?.command == '06')) { // library marker kkossev.commonLib, line 812
        int dataLen = descMap?.data.size() // library marker kkossev.commonLib, line 813
        //log.warn "dataLen=${dataLen}" // library marker kkossev.commonLib, line 814
        //def transid = zigbee.convertHexToInt(descMap?.data[1])           // "transid" is just a "counter", a response will have the same transid as the command // library marker kkossev.commonLib, line 815
        if (dataLen <= 5) { // library marker kkossev.commonLib, line 816
            logWarn "unprocessed short Tuya command response: dp_id=${descMap?.data[3]} dp=${descMap?.data[2]} data=${descMap?.data})" // library marker kkossev.commonLib, line 817
            return // library marker kkossev.commonLib, line 818
        } // library marker kkossev.commonLib, line 819
        boolean isSpammyDeviceProfileDefined = this.respondsTo('isSpammyDeviceProfile') // check if the method exists 05/21/2024 // library marker kkossev.commonLib, line 820
        for (int i = 0; i < (dataLen - 4); ) { // library marker kkossev.commonLib, line 821
            int dp = zigbee.convertHexToInt(descMap?.data[2 + i])          // "dp" field describes the action/message of a command frame // library marker kkossev.commonLib, line 822
            int dp_id = zigbee.convertHexToInt(descMap?.data[3 + i])       // "dp_identifier" is device dependant // library marker kkossev.commonLib, line 823
            int fncmd_len = zigbee.convertHexToInt(descMap?.data[5 + i]) // library marker kkossev.commonLib, line 824
            int fncmd = getTuyaAttributeValue(descMap?.data, i)          // // library marker kkossev.commonLib, line 825
            if (!isChattyDeviceReport(descMap) && isSpammyDeviceProfileDefined && !isSpammyDeviceProfile()) { // library marker kkossev.commonLib, line 826
                logDebug "standardParseTuyaCluster: command=${descMap?.command} dp_id=${dp_id} dp=${dp} (0x${descMap?.data[2 + i]}) fncmd=${fncmd} fncmd_len=${fncmd_len} (index=${i})" // library marker kkossev.commonLib, line 827
            } // library marker kkossev.commonLib, line 828
            standardProcessTuyaDP(descMap, dp, dp_id, fncmd) // library marker kkossev.commonLib, line 829
            i = i + fncmd_len + 4 // library marker kkossev.commonLib, line 830
        } // library marker kkossev.commonLib, line 831
    } // library marker kkossev.commonLib, line 832
    else { // library marker kkossev.commonLib, line 833
        logWarn "standardParseTuyaCluster: unprocessed Tuya cluster command ${descMap?.command} data=${descMap?.data}" // library marker kkossev.commonLib, line 834
    } // library marker kkossev.commonLib, line 835
} // library marker kkossev.commonLib, line 836

// called from the standardParseTuyaCluster method for each DP chunk in the messages (usually one, but could be multiple DPs in one message) // library marker kkossev.commonLib, line 838
void standardProcessTuyaDP(final Map descMap, final int dp, final int dp_id, final int fncmd, final int dp_len=0) { // library marker kkossev.commonLib, line 839
    logTrace "standardProcessTuyaDP: <b> checking customProcessTuyaDp</b> dp=${dp} dp_id=${dp_id} fncmd=${fncmd} dp_len=${dp_len}" // library marker kkossev.commonLib, line 840
    if (this.respondsTo('customProcessTuyaDp')) { // library marker kkossev.commonLib, line 841
        //logTrace 'standardProcessTuyaDP: customProcessTuyaDp exists, calling it...' // library marker kkossev.commonLib, line 842
        if (customProcessTuyaDp(descMap, dp, dp_id, fncmd, dp_len) == true) { // library marker kkossev.commonLib, line 843
            return       // EF00 DP has been processed in the custom handler - we are done! // library marker kkossev.commonLib, line 844
        } // library marker kkossev.commonLib, line 845
    } // library marker kkossev.commonLib, line 846
    // check if DeviceProfile processing method exists (deviceProfieLib should be included in the main driver) // library marker kkossev.commonLib, line 847
    if (this.respondsTo('processTuyaDPfromDeviceProfile')) { // library marker kkossev.commonLib, line 848
        //logTrace 'standardProcessTuyaDP: processTuyaDPfromDeviceProfile exists, calling it...' // library marker kkossev.commonLib, line 849
        if (this.respondsTo('isInCooldown') && isInCooldown()) { // library marker kkossev.commonLib, line 850
            logDebug "standardProcessTuyaDP: device is in cooldown, skipping processing of dp=${dp} dp_id=${dp_id} fncmd=${fncmd} dp_len=${dp_len}" // library marker kkossev.commonLib, line 851
            return // library marker kkossev.commonLib, line 852
        } // library marker kkossev.commonLib, line 853
        if (this.respondsTo('ensureCurrentProfileLoaded')) { // library marker kkossev.commonLib, line 854
            ensureCurrentProfileLoaded() // library marker kkossev.commonLib, line 855
        } // library marker kkossev.commonLib, line 856
        if (processTuyaDPfromDeviceProfile(descMap, dp, dp_id, fncmd, dp_len) == true) { // library marker kkossev.commonLib, line 857
            return      // sucessfuly processed the new way - we are done.  (version 3.0) // library marker kkossev.commonLib, line 858
        } // library marker kkossev.commonLib, line 859
    } // library marker kkossev.commonLib, line 860
    logWarn "<b>NOT PROCESSED</b> Tuya cmd: dp=${dp} value=${fncmd} descMap.data = ${descMap?.data}" // library marker kkossev.commonLib, line 861
} // library marker kkossev.commonLib, line 862

public int getTuyaAttributeValue(final List<String> _data, final int index) { // library marker kkossev.commonLib, line 864
    int retValue = 0 // library marker kkossev.commonLib, line 865
    if (_data.size() >= 6) { // library marker kkossev.commonLib, line 866
        int dataLength = zigbee.convertHexToInt(_data[5 + index]) // library marker kkossev.commonLib, line 867
        if (dataLength == 0) { return 0 } // library marker kkossev.commonLib, line 868
        int power = 1 // library marker kkossev.commonLib, line 869
        for (i in dataLength..1) { // library marker kkossev.commonLib, line 870
            retValue = retValue + power * zigbee.convertHexToInt(_data[index + i + 5]) // library marker kkossev.commonLib, line 871
            power = power * 256 // library marker kkossev.commonLib, line 872
        } // library marker kkossev.commonLib, line 873
    } // library marker kkossev.commonLib, line 874
    return retValue // library marker kkossev.commonLib, line 875
} // library marker kkossev.commonLib, line 876

public List<String> getTuyaCommand(String dp, String dp_type, String fncmd, int tuyaCmdDefault = SETDATA) { return sendTuyaCommand(dp, dp_type, fncmd, tuyaCmdDefault) } // library marker kkossev.commonLib, line 878

public List<String> sendTuyaCommand(String dp, String dp_type, String fncmd, int tuyaCmdDefault = SETDATA) { // library marker kkossev.commonLib, line 880
    List<String> cmds = [] // library marker kkossev.commonLib, line 881
    int ep = safeToInt(state.destinationEP) // library marker kkossev.commonLib, line 882
    if (ep == null || ep == 0) { ep = 1 } // library marker kkossev.commonLib, line 883
    int tuyaCmd // library marker kkossev.commonLib, line 884
    // added 07/01/2024 - deviceProfilesV3 device key tuyaCmd:04 : owerwrite all sendTuyaCommand calls for a specfic device profile, if specified! // library marker kkossev.commonLib, line 885
    if (this.respondsTo('getDEVICE') && getDEVICE()?.device?.tuyaCmd != null) { // library marker kkossev.commonLib, line 886
        tuyaCmd = getDEVICE().device.tuyaCmd // library marker kkossev.commonLib, line 887
    } // library marker kkossev.commonLib, line 888
    else { // library marker kkossev.commonLib, line 889
        tuyaCmd = tuyaCmdDefault // 0x00 is the default command for most of the Tuya devices, except some .. // library marker kkossev.commonLib, line 890
    } // library marker kkossev.commonLib, line 891
    // Get delay from device profile or use default - guarded the same way as tuyaCmd above, because a driver that // library marker kkossev.commonLib, line 892
    // includes commonLib but NOT deviceProfileLib has no DEVICE at all (BUGS.md A3). // library marker kkossev.commonLib, line 893
    int tuyaDelay = (this.respondsTo('getDEVICE') ? (getDEVICE()?.device?.tuyaDelay as Integer) : null) ?: 201 // library marker kkossev.commonLib, line 894
    String tuyaPayload = PACKET_ID + dp + dp_type + zigbee.convertToHexString((int)(fncmd.length() / 2), 4) + fncmd // library marker kkossev.commonLib, line 895
    // deviceProfile device key disableDefaultResponse:true - suppress the ZCL Default Response that the device is // library marker kkossev.commonLib, line 896
    // otherwise obliged to send for every EF00 command (Tuya answers 0x01 'Failure' regardless of the outcome). // library marker kkossev.commonLib, line 897
    // zigbee.command() always leaves the frame control 'disable default response' bit clear, so the frame has to be // library marker kkossev.commonLib, line 898
    // hand-built as 'he raw' with frame control 0x11 (bit0-1 = cluster specific, bit4 = disable default response). // library marker kkossev.commonLib, line 899
    boolean disableDefaultRsp = this.respondsTo('getDEVICE') ? (getDEVICE()?.device?.disableDefaultResponse == true) : false // library marker kkossev.commonLib, line 900
    if (disableDefaultRsp) { // library marker kkossev.commonLib, line 901
        String epHex  = zigbee.convertToHexString(ep, 2) // library marker kkossev.commonLib, line 902
        String cmdHex = zigbee.convertToHexString(tuyaCmd, 2) // library marker kkossev.commonLib, line 903
        cmds = ["he raw 0x${device.deviceNetworkId} 0x01 0x${epHex} 0x${zigbee.convertToHexString(CLUSTER_TUYA, 4)} {11 ${getZclSeqNo()} ${cmdHex} ${tuyaPayload}} {0x0104}", "delay ${tuyaDelay}"] // library marker kkossev.commonLib, line 904
    } // library marker kkossev.commonLib, line 905
    else { // library marker kkossev.commonLib, line 906
        cmds = zigbee.command(CLUSTER_TUYA, tuyaCmd, [destEndpoint :ep], delay = tuyaDelay, tuyaPayload) // library marker kkossev.commonLib, line 907
    } // library marker kkossev.commonLib, line 908
    logDebug "getTuyaCommand (dp=$dp fncmd=$fncmd dp_type=$dp_type disableDefaultRsp=${disableDefaultRsp}) = ${cmds}" // library marker kkossev.commonLib, line 909
    return cmds // library marker kkossev.commonLib, line 910
} // library marker kkossev.commonLib, line 911

// ZCL sequence number for hand-built 'he raw' frames - zigbee.command() manages its own, 'he raw' does not. // library marker kkossev.commonLib, line 913
// Must increment, otherwise a burst of writes goes out with a duplicate sequence number. // library marker kkossev.commonLib, line 914
private String getZclSeqNo() { // library marker kkossev.commonLib, line 915
    if (state.lastTx == null) { state.lastTx = [:] } // library marker kkossev.commonLib, line 916
    int seq = safeToInt(state.lastTx['zclSeq']) + 1 // library marker kkossev.commonLib, line 917
    if (seq > 0xFF) { seq = 1 } // library marker kkossev.commonLib, line 918
    state.lastTx['zclSeq'] = seq // library marker kkossev.commonLib, line 919
    return zigbee.convertToHexString(seq, 2) // library marker kkossev.commonLib, line 920
} // library marker kkossev.commonLib, line 921

private String getPACKET_ID() { return zigbee.convertToHexString(new Random().nextInt(65536), 4) } // library marker kkossev.commonLib, line 923

public void tuyaTest(String dpCommand, String dpValue, String dpTypeString ) { // library marker kkossev.commonLib, line 925
    String dpType   = dpTypeString == 'DP_TYPE_VALUE' ? DP_TYPE_VALUE : dpTypeString == 'DP_TYPE_BOOL' ? DP_TYPE_BOOL : dpTypeString == 'DP_TYPE_ENUM' ? DP_TYPE_ENUM : null // library marker kkossev.commonLib, line 926
    String dpValHex = dpTypeString == 'DP_TYPE_VALUE' ? zigbee.convertToHexString(dpValue as int, 8) : dpValue // library marker kkossev.commonLib, line 927
    if (settings?.logEnable) { log.warn "${device.displayName}  sending TEST command=${dpCommand} value=${dpValue} ($dpValHex) type=${dpType}" } // library marker kkossev.commonLib, line 928
    sendZigbeeCommands( sendTuyaCommand(dpCommand, dpType, dpValHex) ) // library marker kkossev.commonLib, line 929
} // library marker kkossev.commonLib, line 930


public List<String> tuyaBlackMagic() { // library marker kkossev.commonLib, line 933
    int ep = safeToInt(state.destinationEP ?: 01) // library marker kkossev.commonLib, line 934
    if (ep == null || ep == 0) { ep = 1 } // library marker kkossev.commonLib, line 935
    logInfo 'tuyaBlackMagic()...' // library marker kkossev.commonLib, line 936
    return zigbee.readAttribute(0x0000, [0x0004, 0x000, 0x0001, 0x0005, 0x0007, 0xfffe], [destEndpoint :ep], delay = 200) // library marker kkossev.commonLib, line 937
} // library marker kkossev.commonLib, line 938

public List<String> queryAllTuyaDP() { // library marker kkossev.commonLib, line 940
    logTrace 'queryAllTuyaDP()' // library marker kkossev.commonLib, line 941
    List<String> cmds = zigbee.command(0xEF00, 0x03) // library marker kkossev.commonLib, line 942
    return cmds // library marker kkossev.commonLib, line 943
} // library marker kkossev.commonLib, line 944

public void aqaraBlackMagic() { // library marker kkossev.commonLib, line 946
    List<String> cmds = [] // library marker kkossev.commonLib, line 947
    if (this.respondsTo('customAqaraBlackMagic')) { // library marker kkossev.commonLib, line 948
        cmds = customAqaraBlackMagic() // library marker kkossev.commonLib, line 949
    } // library marker kkossev.commonLib, line 950
    if (cmds != null && !cmds.isEmpty()) { // library marker kkossev.commonLib, line 951
        logDebug 'sending aqaraBlackMagic()' // library marker kkossev.commonLib, line 952
        sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 953
        return // library marker kkossev.commonLib, line 954
    } // library marker kkossev.commonLib, line 955
    logDebug 'aqaraBlackMagic() was SKIPPED' // library marker kkossev.commonLib, line 956
} // library marker kkossev.commonLib, line 957

// Invoked from configure() // library marker kkossev.commonLib, line 959
public List<String> initializeDevice() { // library marker kkossev.commonLib, line 960
    List<String> cmds = [] // library marker kkossev.commonLib, line 961
    logInfo 'initializeDevice...' // library marker kkossev.commonLib, line 962
    if (this.respondsTo('customInitializeDevice')) { // library marker kkossev.commonLib, line 963
        List<String> customCmds = customInitializeDevice() // library marker kkossev.commonLib, line 964
        if (customCmds != null && !customCmds.isEmpty()) { cmds +=  customCmds } // library marker kkossev.commonLib, line 965
    } // library marker kkossev.commonLib, line 966
    else { logDebug 'no customInitializeDevice method defined' } // library marker kkossev.commonLib, line 967
    logDebug "initializeDevice(): cmds=${cmds}" // library marker kkossev.commonLib, line 968
    return cmds // library marker kkossev.commonLib, line 969
} // library marker kkossev.commonLib, line 970

// Invoked from configure() // library marker kkossev.commonLib, line 972
public List<String> configureDevice() { // library marker kkossev.commonLib, line 973
    List<String> cmds = [] // library marker kkossev.commonLib, line 974
    logInfo 'configureDevice...' // library marker kkossev.commonLib, line 975
    if (this.respondsTo('customConfigureDevice')) { // library marker kkossev.commonLib, line 976
        List<String> customCmds = customConfigureDevice() // library marker kkossev.commonLib, line 977
        if (customCmds != null && !customCmds.isEmpty()) { cmds +=  customCmds } // library marker kkossev.commonLib, line 978
    } // library marker kkossev.commonLib, line 979
    else { logDebug 'no customConfigureDevice method defined' } // library marker kkossev.commonLib, line 980
    // sendZigbeeCommands(cmds) changed 03/04/2024 // library marker kkossev.commonLib, line 981
    logDebug "configureDevice(): cmds=${cmds}" // library marker kkossev.commonLib, line 982
    return cmds // library marker kkossev.commonLib, line 983
} // library marker kkossev.commonLib, line 984

/* // library marker kkossev.commonLib, line 986
 * ----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 987
 * Hubitat default handlers methods // library marker kkossev.commonLib, line 988
 * ----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 989
*/ // library marker kkossev.commonLib, line 990

List<String> customHandlers(final List customHandlersList) { // library marker kkossev.commonLib, line 992
    List<String> cmds = [] // library marker kkossev.commonLib, line 993
    if (customHandlersList != null && !customHandlersList.isEmpty()) { // library marker kkossev.commonLib, line 994
        customHandlersList.each { handler -> // library marker kkossev.commonLib, line 995
            if (this.respondsTo(handler)) { // library marker kkossev.commonLib, line 996
                List<String> customCmds = this."${handler}"() // library marker kkossev.commonLib, line 997
                if (customCmds != null && !customCmds.isEmpty()) { cmds +=  customCmds } // library marker kkossev.commonLib, line 998
            } // library marker kkossev.commonLib, line 999
        } // library marker kkossev.commonLib, line 1000
    } // library marker kkossev.commonLib, line 1001
    return cmds // library marker kkossev.commonLib, line 1002
} // library marker kkossev.commonLib, line 1003

public void refresh() { // library marker kkossev.commonLib, line 1005
    logDebug "refresh()... DEVICE_TYPE is ${DEVICE_TYPE} model=${device.getDataValue('model')} manufacturer=${device.getDataValue('manufacturer')}" // library marker kkossev.commonLib, line 1006
    checkDriverVersion(state) // library marker kkossev.commonLib, line 1007
    List<String> cmds = [], customCmds = [] // library marker kkossev.commonLib, line 1008
    if (this.respondsTo('customRefresh')) {     // if there is a customRefresh() method defined in the main driver, call it // library marker kkossev.commonLib, line 1009
        customCmds = customRefresh() // library marker kkossev.commonLib, line 1010
        if (customCmds != null && !customCmds.isEmpty()) { cmds +=  customCmds } else { logDebug 'no customRefresh method defined' } // library marker kkossev.commonLib, line 1011
    } // library marker kkossev.commonLib, line 1012
    else {  // call all known libraryRefresh methods // library marker kkossev.commonLib, line 1013
        customCmds = customHandlers(['onOffRefresh', 'groupsRefresh', 'batteryRefresh', 'levelRefresh', 'temperatureRefresh', 'humidityRefresh', 'illuminanceRefresh']) // library marker kkossev.commonLib, line 1014
        if (customCmds != null && !customCmds.isEmpty()) { cmds +=  customCmds } else { logDebug 'no libraries refresh() defined' } // library marker kkossev.commonLib, line 1015
    } // library marker kkossev.commonLib, line 1016
    if (cmds != null && !cmds.isEmpty()) { // library marker kkossev.commonLib, line 1017
        logDebug "refresh() cmds=${cmds}" // library marker kkossev.commonLib, line 1018
        setRefreshRequest()    // 3 seconds // library marker kkossev.commonLib, line 1019
        sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 1020
    } // library marker kkossev.commonLib, line 1021
    else { // library marker kkossev.commonLib, line 1022
        logDebug "no refresh() commands defined for device type ${DEVICE_TYPE}" // library marker kkossev.commonLib, line 1023
    } // library marker kkossev.commonLib, line 1024
} // library marker kkossev.commonLib, line 1025

public void setRefreshRequest()   { if (state.states == null) { state.states = [:] } ; state.states['isRefresh'] = true; runInMillis(REFRESH_TIMER, 'clearRefreshRequest', [overwrite: true]) } // library marker kkossev.commonLib, line 1027
public void clearRefreshRequest() { if (state.states == null) { state.states = [:] } ; state.states['isRefresh'] = false } // library marker kkossev.commonLib, line 1028
public void clearInfoEvent()      { sendInfoEvent('clear') } // library marker kkossev.commonLib, line 1029

public void sendInfoEvent(String info=null) { // library marker kkossev.commonLib, line 1031
    if (info == null || info == 'clear') { // library marker kkossev.commonLib, line 1032
        logDebug 'clearing the Status event' // library marker kkossev.commonLib, line 1033
        sendEvent(name: '_status_', value: 'clear', type: 'digital') // library marker kkossev.commonLib, line 1034
    } // library marker kkossev.commonLib, line 1035
    else { // library marker kkossev.commonLib, line 1036
        logInfo "${info}" // library marker kkossev.commonLib, line 1037
        sendEvent(name: '_status_', value: info, type: 'digital') // library marker kkossev.commonLib, line 1038
        runIn(INFO_AUTO_CLEAR_PERIOD, 'clearInfoEvent')            // automatically clear the Info attribute after 1 minute // library marker kkossev.commonLib, line 1039
    } // library marker kkossev.commonLib, line 1040
} // library marker kkossev.commonLib, line 1041

public void ping() { // library marker kkossev.commonLib, line 1043
    if (state.lastTx == null ) { state.lastTx = [:] } ; state.lastTx['pingTime'] = new Date().getTime() // library marker kkossev.commonLib, line 1044
    if (state.states == null ) { state.states = [:] } ; state.states['isPing'] = true // library marker kkossev.commonLib, line 1045
    scheduleCommandTimeoutCheck() // library marker kkossev.commonLib, line 1046
    int  pingAttr = (device.getDataValue('manufacturer') == 'SONOFF') ? 0x05 : PING_ATTR_ID // library marker kkossev.commonLib, line 1047
    if (isVirtual()) { runInMillis(10, 'virtualPong') } // library marker kkossev.commonLib, line 1048
    else if (device.getDataValue('manufacturer') == 'Aqara') { // library marker kkossev.commonLib, line 1049
        logDebug 'Aqara device ping...' // library marker kkossev.commonLib, line 1050
        sendZigbeeCommands(zigbee.readAttribute(zigbee.BASIC_CLUSTER, pingAttr, [destEndpoint: 0x01], 0) ) // library marker kkossev.commonLib, line 1051
    } // library marker kkossev.commonLib, line 1052
    else { sendZigbeeCommands(zigbee.readAttribute(zigbee.BASIC_CLUSTER, pingAttr, [:], 0) ) } // library marker kkossev.commonLib, line 1053
    logDebug 'ping...' // library marker kkossev.commonLib, line 1054
} // library marker kkossev.commonLib, line 1055

private void virtualPong() { // library marker kkossev.commonLib, line 1057
    logDebug 'virtualPing: pong!' // library marker kkossev.commonLib, line 1058
    Long now = new Date().getTime() // library marker kkossev.commonLib, line 1059
    int timeRunning = now.toInteger() - (state.lastTx['pingTime'] ?: '0').toInteger() // library marker kkossev.commonLib, line 1060
    if (timeRunning > 0 && timeRunning < MAX_PING_MILISECONDS) { // library marker kkossev.commonLib, line 1061
        state.stats['pingsOK'] = (state.stats['pingsOK'] ?: 0) + 1 // library marker kkossev.commonLib, line 1062
        if (timeRunning < safeToInt((state.stats['pingsMin'] ?: '9999'))) { state.stats['pingsMin'] = timeRunning } // library marker kkossev.commonLib, line 1063
        if (timeRunning > safeToInt((state.stats['pingsMax'] ?: '0')))   { state.stats['pingsMax'] = timeRunning } // library marker kkossev.commonLib, line 1064
        state.stats['pingsAvg'] = approxRollingAverage(safeToDouble(state.stats['pingsAvg']), safeToDouble(timeRunning)) as int // library marker kkossev.commonLib, line 1065
        sendRttEvent() // library marker kkossev.commonLib, line 1066
    } // library marker kkossev.commonLib, line 1067
    else { // library marker kkossev.commonLib, line 1068
        logWarn "unexpected ping timeRunning=${timeRunning} " // library marker kkossev.commonLib, line 1069
    } // library marker kkossev.commonLib, line 1070
    state.states['isPing'] = false // library marker kkossev.commonLib, line 1071
    unscheduleCommandTimeoutCheck(state) // library marker kkossev.commonLib, line 1072
} // library marker kkossev.commonLib, line 1073

public void sendRttEvent( String value=null) { // library marker kkossev.commonLib, line 1075
    Long now = new Date().getTime() // library marker kkossev.commonLib, line 1076
    if (state.lastTx == null ) { state.lastTx = [:] } // library marker kkossev.commonLib, line 1077
    int timeRunning = now.toInteger() - (state.lastTx['pingTime'] ?: now).toInteger() // library marker kkossev.commonLib, line 1078
    String descriptionText = "Round-trip time is ${timeRunning} ms (min=${state.stats['pingsMin']} max=${state.stats['pingsMax']} average=${state.stats['pingsAvg']})" // library marker kkossev.commonLib, line 1079
    if (value == null) { // library marker kkossev.commonLib, line 1080
        logInfo "${descriptionText}" // library marker kkossev.commonLib, line 1081
        sendEvent(name: 'rtt', value: timeRunning, descriptionText: descriptionText, unit: 'ms', type: 'physical') // library marker kkossev.commonLib, line 1082
    } // library marker kkossev.commonLib, line 1083
    else { // library marker kkossev.commonLib, line 1084
        descriptionText = "Round-trip time : ${value}" // library marker kkossev.commonLib, line 1085
        logInfo "${descriptionText}" // library marker kkossev.commonLib, line 1086
        sendEvent(name: 'rtt', value: value, descriptionText: descriptionText, type: 'physical') // library marker kkossev.commonLib, line 1087
    } // library marker kkossev.commonLib, line 1088
} // library marker kkossev.commonLib, line 1089

private String clusterLookup(final Object cluster) { // library marker kkossev.commonLib, line 1091
    if (cluster != null) { // library marker kkossev.commonLib, line 1092
        return zigbee.clusterLookup(cluster.toInteger()) ?: "private cluster 0x${intToHexStr(cluster.toInteger())}" // library marker kkossev.commonLib, line 1093
    } // library marker kkossev.commonLib, line 1094
    logWarn 'cluster is NULL!' // library marker kkossev.commonLib, line 1095
    return 'NULL' // library marker kkossev.commonLib, line 1096
} // library marker kkossev.commonLib, line 1097

private void scheduleCommandTimeoutCheck(int delay = COMMAND_TIMEOUT) { // library marker kkossev.commonLib, line 1099
    if (state.states == null) { state.states = [:] } // library marker kkossev.commonLib, line 1100
    state.states['isTimeoutCheck'] = true // library marker kkossev.commonLib, line 1101
    runIn(delay, 'deviceCommandTimeout') // library marker kkossev.commonLib, line 1102
} // library marker kkossev.commonLib, line 1103

// unschedule() is a very time consuming operation : ~ 5 milliseconds per call ! // library marker kkossev.commonLib, line 1105
void unscheduleCommandTimeoutCheck(final Map state) {   // can not be static :( // library marker kkossev.commonLib, line 1106
    if (state.states == null) { state.states = [:] } // library marker kkossev.commonLib, line 1107
    if (state.states['isTimeoutCheck'] == true) { // library marker kkossev.commonLib, line 1108
        state.states['isTimeoutCheck'] = false // library marker kkossev.commonLib, line 1109
        unschedule('deviceCommandTimeout') // library marker kkossev.commonLib, line 1110
    } // library marker kkossev.commonLib, line 1111
} // library marker kkossev.commonLib, line 1112

void deviceCommandTimeout() { // library marker kkossev.commonLib, line 1114
    logWarn 'no response received (sleepy device or offline?)' // library marker kkossev.commonLib, line 1115
    sendRttEvent('timeout') // library marker kkossev.commonLib, line 1116
    state.stats['pingsFail'] = (state.stats['pingsFail'] ?: 0) + 1 // library marker kkossev.commonLib, line 1117
    if (state.health?.isHealthCheck == true) { // library marker kkossev.commonLib, line 1118
        logWarn 'device health check failed!' // library marker kkossev.commonLib, line 1119
        state.health?.checkCtr3 = (state.health?.checkCtr3 ?: 0 ) + 1 // library marker kkossev.commonLib, line 1120
        if (state.health?.checkCtr3 >= PRESENCE_COUNT_THRESHOLD) { // library marker kkossev.commonLib, line 1121
            if ((device.currentValue('healthStatus') ?: 'unknown') != 'offline' ) { // library marker kkossev.commonLib, line 1122
                sendHealthStatusEvent('offline') // library marker kkossev.commonLib, line 1123
            } // library marker kkossev.commonLib, line 1124
        } // library marker kkossev.commonLib, line 1125
        state.health['isHealthCheck'] = false // library marker kkossev.commonLib, line 1126
    } // library marker kkossev.commonLib, line 1127
} // library marker kkossev.commonLib, line 1128

private void scheduleDeviceHealthCheck(final int intervalMins, final int healthMethod) { // library marker kkossev.commonLib, line 1130
    if (healthMethod == 1 || healthMethod == 2)  { // library marker kkossev.commonLib, line 1131
        String cron = getCron( intervalMins * 60 ) // library marker kkossev.commonLib, line 1132
        schedule(cron, 'deviceHealthCheck') // library marker kkossev.commonLib, line 1133
        logDebug "deviceHealthCheck is scheduled every ${intervalMins} minutes" // library marker kkossev.commonLib, line 1134
    } // library marker kkossev.commonLib, line 1135
    else { // library marker kkossev.commonLib, line 1136
        logWarn 'deviceHealthCheck is not scheduled!' // library marker kkossev.commonLib, line 1137
        unschedule('deviceHealthCheck') // library marker kkossev.commonLib, line 1138
    } // library marker kkossev.commonLib, line 1139
} // library marker kkossev.commonLib, line 1140

private void unScheduleDeviceHealthCheck() { // library marker kkossev.commonLib, line 1142
    unschedule('deviceHealthCheck') // library marker kkossev.commonLib, line 1143
    device.deleteCurrentState('healthStatus') // library marker kkossev.commonLib, line 1144
    logWarn 'device health check is disabled!' // library marker kkossev.commonLib, line 1145
} // library marker kkossev.commonLib, line 1146

// called when any event was received from the Zigbee device in the parse() method. // library marker kkossev.commonLib, line 1148
private void setHealthStatusOnline(Map state) { // library marker kkossev.commonLib, line 1149
    if (state.health == null) { state.health = [:] } // library marker kkossev.commonLib, line 1150
    state.health['checkCtr3']  = 0 // library marker kkossev.commonLib, line 1151
    if (!((device.currentValue('healthStatus') ?: 'unknown') in ['online'])) { // library marker kkossev.commonLib, line 1152
        sendHealthStatusEvent('online') // library marker kkossev.commonLib, line 1153
        logInfo 'is now online!' // library marker kkossev.commonLib, line 1154
    } // library marker kkossev.commonLib, line 1155
} // library marker kkossev.commonLib, line 1156

private void deviceHealthCheck() { // library marker kkossev.commonLib, line 1158
    checkDriverVersion(state) // library marker kkossev.commonLib, line 1159
    if (state.health == null) { state.health = [:] } // library marker kkossev.commonLib, line 1160
    int ctr = state.health['checkCtr3'] ?: 0 // library marker kkossev.commonLib, line 1161
    if (ctr  >= PRESENCE_COUNT_THRESHOLD) { // library marker kkossev.commonLib, line 1162
        if ((device.currentValue('healthStatus') ?: 'unknown') != 'offline' ) { // library marker kkossev.commonLib, line 1163
            logWarn 'not present!' // library marker kkossev.commonLib, line 1164
            sendHealthStatusEvent('offline') // library marker kkossev.commonLib, line 1165
        } // library marker kkossev.commonLib, line 1166
    } // library marker kkossev.commonLib, line 1167
    else { // library marker kkossev.commonLib, line 1168
        logDebug "deviceHealthCheck - online (notPresentCounter=${(ctr + 1)})" // library marker kkossev.commonLib, line 1169
    } // library marker kkossev.commonLib, line 1170
    state.health['checkCtr3'] = ctr + 1 // library marker kkossev.commonLib, line 1171
    // added 03/06/2025 // library marker kkossev.commonLib, line 1172
    if (settings?.healthCheckMethod as int == 2) { // library marker kkossev.commonLib, line 1173
        state.health['isHealthCheck'] = true // library marker kkossev.commonLib, line 1174
        ping()  // proactively ping the device... // library marker kkossev.commonLib, line 1175
    } // library marker kkossev.commonLib, line 1176
} // library marker kkossev.commonLib, line 1177

private void sendHealthStatusEvent(final String value) { // library marker kkossev.commonLib, line 1179
    String descriptionText = "healthStatus changed to ${value}" // library marker kkossev.commonLib, line 1180
    sendEvent(name: 'healthStatus', value: value, descriptionText: descriptionText, isStateChange: true, type: 'digital') // library marker kkossev.commonLib, line 1181
    if (value == 'online') { // library marker kkossev.commonLib, line 1182
        logInfo "${descriptionText}" // library marker kkossev.commonLib, line 1183
    } // library marker kkossev.commonLib, line 1184
    else { // library marker kkossev.commonLib, line 1185
        if (settings?.txtEnable) { log.warn "${device.displayName} <b>${descriptionText}</b>" } // library marker kkossev.commonLib, line 1186
    } // library marker kkossev.commonLib, line 1187
} // library marker kkossev.commonLib, line 1188

 // Invoked by Hubitat when the driver configuration is updated // library marker kkossev.commonLib, line 1190
void updated() { // library marker kkossev.commonLib, line 1191
    logInfo 'updated()...' // library marker kkossev.commonLib, line 1192
    checkDriverVersion(state) // library marker kkossev.commonLib, line 1193
    logInfo"driver version ${driverVersionAndTimeStamp()}" // library marker kkossev.commonLib, line 1194
    unschedule() // library marker kkossev.commonLib, line 1195

    if (settings.logEnable) { // library marker kkossev.commonLib, line 1197
        logTrace(settings.toString()) // library marker kkossev.commonLib, line 1198
        runIn(86400, 'logsOff') // library marker kkossev.commonLib, line 1199
    } // library marker kkossev.commonLib, line 1200
    if (settings.traceEnable) { // library marker kkossev.commonLib, line 1201
        logTrace(settings.toString()) // library marker kkossev.commonLib, line 1202
        runIn(1800, 'traceOff') // library marker kkossev.commonLib, line 1203
    } // library marker kkossev.commonLib, line 1204

    final int healthMethod = (settings.healthCheckMethod as Integer) ?: 0 // library marker kkossev.commonLib, line 1206
    if (healthMethod == 1 || healthMethod == 2) {                            //    [0: 'Disabled', 1: 'Activity check', 2: 'Periodic polling'] // library marker kkossev.commonLib, line 1207
        // schedule the periodic timer // library marker kkossev.commonLib, line 1208
        final int interval = (settings.healthCheckInterval as Integer) ?: 0 // library marker kkossev.commonLib, line 1209
        if (interval > 0) { // library marker kkossev.commonLib, line 1210
            //log.trace "healthMethod=${healthMethod} interval=${interval}" // library marker kkossev.commonLib, line 1211
            log.info "scheduling health check every ${interval} minutes by ${HealthcheckMethodOpts.options[healthMethod]} method" // library marker kkossev.commonLib, line 1212
            scheduleDeviceHealthCheck(interval, healthMethod) // library marker kkossev.commonLib, line 1213
        } // library marker kkossev.commonLib, line 1214
    } // library marker kkossev.commonLib, line 1215
    else { // library marker kkossev.commonLib, line 1216
        unScheduleDeviceHealthCheck()        // unschedule the periodic job, depending on the healthMethod // library marker kkossev.commonLib, line 1217
        log.info 'Health Check is disabled!' // library marker kkossev.commonLib, line 1218
    } // library marker kkossev.commonLib, line 1219
    if (this.respondsTo('customUpdated')) { // library marker kkossev.commonLib, line 1220
        customUpdated() // library marker kkossev.commonLib, line 1221
    } // library marker kkossev.commonLib, line 1222

    sendInfoEvent('updated') // library marker kkossev.commonLib, line 1224
} // library marker kkossev.commonLib, line 1225

private void logsOff() { // library marker kkossev.commonLib, line 1227
    logInfo 'debug logging disabled...' // library marker kkossev.commonLib, line 1228
    device.updateSetting('logEnable', [value: 'false', type: 'bool']) // library marker kkossev.commonLib, line 1229
} // library marker kkossev.commonLib, line 1230
private void traceOff() { // library marker kkossev.commonLib, line 1231
    logInfo 'trace logging disabled...' // library marker kkossev.commonLib, line 1232
    device.updateSetting('traceEnable', [value: 'false', type: 'bool']) // library marker kkossev.commonLib, line 1233
} // library marker kkossev.commonLib, line 1234

// the administrative / diagnostic commands drop-down list. Deliberately NOT named 'configure' - overloading the Configuration capability command made the dispatch depend on whether the platform happens to supply an argument // library marker kkossev.commonLib, line 1236
public void deviceUtilities(String command = null) { // library marker kkossev.commonLib, line 1237
    logInfo "deviceUtilities(${command})..." // library marker kkossev.commonLib, line 1238
    if (command == null || !(command in (ConfigureOpts.keySet() as List))) { // library marker kkossev.commonLib, line 1239
        configureHelp(command)      // nothing was selected, or the value is not one of ours - show the help and do nothing else // library marker kkossev.commonLib, line 1240
        return // library marker kkossev.commonLib, line 1241
    } // library marker kkossev.commonLib, line 1242
    // // library marker kkossev.commonLib, line 1243
    String func // library marker kkossev.commonLib, line 1244
    try { // library marker kkossev.commonLib, line 1245
        func = ConfigureOpts[command]?.function // library marker kkossev.commonLib, line 1246
        "$func"() // library marker kkossev.commonLib, line 1247
    } // library marker kkossev.commonLib, line 1248
    catch (e) { // library marker kkossev.commonLib, line 1249
        logWarn "Exception ${e} caught while processing <b>$func</b>(<b>$value</b>)" // library marker kkossev.commonLib, line 1250
        return // library marker kkossev.commonLib, line 1251
    } // library marker kkossev.commonLib, line 1252
    logInfo "executed '${func}'" // library marker kkossev.commonLib, line 1253
} // library marker kkossev.commonLib, line 1254

/* groovylint-disable-next-line UnusedMethodParameter */ // library marker kkossev.commonLib, line 1256
void configureHelp(final String val = null) { // library marker kkossev.commonLib, line 1257
    logInfo "select one of the commands from the list: ${ConfigureOpts.keySet() as List}" // library marker kkossev.commonLib, line 1258
    sendInfoEvent('Please select a command from the drop-down list')      // short _status_ event, auto-cleared after INFO_AUTO_CLEAR_PERIOD // library marker kkossev.commonLib, line 1259
} // library marker kkossev.commonLib, line 1260

public void loadAllDefaults() { // library marker kkossev.commonLib, line 1262
    logDebug 'loadAllDefaults() !!!' // library marker kkossev.commonLib, line 1263
    deleteAllSettings() // library marker kkossev.commonLib, line 1264
    deleteAllCurrentStates() // library marker kkossev.commonLib, line 1265
    deleteAllScheduledJobs() // library marker kkossev.commonLib, line 1266
    deleteAllStates() // library marker kkossev.commonLib, line 1267
    deleteAllChildDevices() // library marker kkossev.commonLib, line 1268

    initialize() // library marker kkossev.commonLib, line 1270
    configureNow()     // calls  also   configureDevice()   // bug fixed 04/03/2024 // library marker kkossev.commonLib, line 1271
    updated() // library marker kkossev.commonLib, line 1272
    sendInfoEvent('All Defaults Loaded! F5 to refresh') // library marker kkossev.commonLib, line 1273
} // library marker kkossev.commonLib, line 1274

private void configureNow() { // library marker kkossev.commonLib, line 1276
    configure() // library marker kkossev.commonLib, line 1277
} // library marker kkossev.commonLib, line 1278

/** // library marker kkossev.commonLib, line 1280
 * Send configuration parameters to the device // library marker kkossev.commonLib, line 1281
 * Invoked when device is first installed and when the user updates the configuration  TODO // library marker kkossev.commonLib, line 1282
 * @return sends zigbee commands // library marker kkossev.commonLib, line 1283
 */ // library marker kkossev.commonLib, line 1284
void configure() { // library marker kkossev.commonLib, line 1285
    List<String> cmds = [] // library marker kkossev.commonLib, line 1286
    if (state.stats == null) { state.stats = [:] } ; state.stats.cfgCtr = (state.stats.cfgCtr ?: 0) + 1 // library marker kkossev.commonLib, line 1287
    logInfo "configure()... cfgCtr=${state.stats.cfgCtr}" // library marker kkossev.commonLib, line 1288
    logDebug "configure(): settings: $settings" // library marker kkossev.commonLib, line 1289
    if (isTuya()) { // library marker kkossev.commonLib, line 1290
        cmds += tuyaBlackMagic() // library marker kkossev.commonLib, line 1291
    } // library marker kkossev.commonLib, line 1292
    aqaraBlackMagic()   // zigbee commands are sent here! // library marker kkossev.commonLib, line 1293
    List<String> initCmds = initializeDevice() // library marker kkossev.commonLib, line 1294
    if (initCmds != null && !initCmds.isEmpty()) { cmds += initCmds } // library marker kkossev.commonLib, line 1295
    List<String> cfgCmds = configureDevice() // library marker kkossev.commonLib, line 1296
    if (cfgCmds != null && !cfgCmds.isEmpty()) { cmds += cfgCmds } // library marker kkossev.commonLib, line 1297
    if (cmds != null && !cmds.isEmpty()) { // library marker kkossev.commonLib, line 1298
        sendZigbeeCommands(cmds) // library marker kkossev.commonLib, line 1299
        logDebug "configure(): sent cmds = ${cmds}" // library marker kkossev.commonLib, line 1300
        sendInfoEvent('sent device configuration') // library marker kkossev.commonLib, line 1301
    } // library marker kkossev.commonLib, line 1302
    else { // library marker kkossev.commonLib, line 1303
        logDebug "configure(): no commands defined for device type ${DEVICE_TYPE}" // library marker kkossev.commonLib, line 1304
    } // library marker kkossev.commonLib, line 1305
} // library marker kkossev.commonLib, line 1306

 // Invoked when the device is installed with this driver automatically selected. // library marker kkossev.commonLib, line 1308
void installed() { // library marker kkossev.commonLib, line 1309
    if (state.stats == null) { state.stats = [:] } ; state.stats.instCtr = (state.stats.instCtr ?: 0) + 1 // library marker kkossev.commonLib, line 1310
    logInfo "installed()... instCtr=${state.stats.instCtr}" // library marker kkossev.commonLib, line 1311
    // populate some default values for attributes // library marker kkossev.commonLib, line 1312
    sendEvent(name: 'healthStatus', value: 'unknown', descriptionText: 'device was installed', type: 'digital') // library marker kkossev.commonLib, line 1313
    sendEvent(name: 'powerSource',  value: 'unknown', descriptionText: 'device was installed', type: 'digital') // library marker kkossev.commonLib, line 1314
    sendInfoEvent('installed') // library marker kkossev.commonLib, line 1315
    runIn(3, 'updated') // library marker kkossev.commonLib, line 1316
    runIn(5, 'queryPowerSource') // library marker kkossev.commonLib, line 1317
} // library marker kkossev.commonLib, line 1318

private void queryPowerSource() { // library marker kkossev.commonLib, line 1320
    sendZigbeeCommands(zigbee.readAttribute(zigbee.BASIC_CLUSTER, 0x0007, [:], 0)) // library marker kkossev.commonLib, line 1321
} // library marker kkossev.commonLib, line 1322

 // Invoked from 'LoadAllDefaults' // library marker kkossev.commonLib, line 1324
private void initialize() { // library marker kkossev.commonLib, line 1325
    if (state.stats == null) { state.stats = [:] } ; state.stats.initCtr = (state.stats.initCtr ?: 0) + 1 // library marker kkossev.commonLib, line 1326
    logDebug "initialize()... initCtr=${state.stats.initCtr}" // library marker kkossev.commonLib, line 1327
    if (device.getDataValue('powerSource') == null) { // library marker kkossev.commonLib, line 1328
        logDebug "initializing device powerSource 'unknown'" // library marker kkossev.commonLib, line 1329
        sendEvent(name: 'powerSource', value: 'unknown', type: 'digital') // library marker kkossev.commonLib, line 1330
    } // library marker kkossev.commonLib, line 1331
    if (this.respondsTo('customInitialize')) { customInitialize() }  // library marker kkossev.commonLib, line 1332
    initializeVars(fullInit = true) // library marker kkossev.commonLib, line 1333
    updateTuyaVersion() // library marker kkossev.commonLib, line 1334
    updateAqaraVersion() // library marker kkossev.commonLib, line 1335
} // library marker kkossev.commonLib, line 1336

/* // library marker kkossev.commonLib, line 1338
 *----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 1339
 * kkossev drivers commonly used functions // library marker kkossev.commonLib, line 1340
 *----------------------------------------------------------------------------- // library marker kkossev.commonLib, line 1341
*/ // library marker kkossev.commonLib, line 1342

static Integer safeToInt(Object val, Integer defaultVal=0) { // library marker kkossev.commonLib, line 1344
    return "${val}"?.isInteger() ? "${val}".toInteger() : defaultVal // library marker kkossev.commonLib, line 1345
} // library marker kkossev.commonLib, line 1346

static Double safeToDouble(Object val, Double defaultVal=0.0) { // library marker kkossev.commonLib, line 1348
    return "${val}"?.isDouble() ? "${val}".toDouble() : defaultVal // library marker kkossev.commonLib, line 1349
} // library marker kkossev.commonLib, line 1350

static BigDecimal safeToBigDecimal(Object val, BigDecimal defaultVal=0.0) { // library marker kkossev.commonLib, line 1352
    return "${val}"?.isBigDecimal() ? "${val}".toBigDecimal() : defaultVal // library marker kkossev.commonLib, line 1353
} // library marker kkossev.commonLib, line 1354

public void sendZigbeeCommands(List<String> cmd) { // library marker kkossev.commonLib, line 1356
    if (cmd == null || cmd.isEmpty()) { // library marker kkossev.commonLib, line 1357
        logWarn "sendZigbeeCommands: list is empty! cmd=${cmd}" // library marker kkossev.commonLib, line 1358
        return // library marker kkossev.commonLib, line 1359
    } // library marker kkossev.commonLib, line 1360
    hubitat.device.HubMultiAction allActions = new hubitat.device.HubMultiAction() // library marker kkossev.commonLib, line 1361
    cmd.each { // library marker kkossev.commonLib, line 1362
        if (it == null || it.isEmpty() || it == 'null') { // library marker kkossev.commonLib, line 1363
            logWarn "sendZigbeeCommands it: no commands to send! it=${it} (cmd=${cmd})" // library marker kkossev.commonLib, line 1364
            return // library marker kkossev.commonLib, line 1365
        } // library marker kkossev.commonLib, line 1366
        allActions.add(new hubitat.device.HubAction(it, hubitat.device.Protocol.ZIGBEE)) // library marker kkossev.commonLib, line 1367
        if (state.stats != null) { state.stats['txCtr'] = (state.stats['txCtr'] ?: 0) + 1 } else { state.stats = [:] } // library marker kkossev.commonLib, line 1368
    } // library marker kkossev.commonLib, line 1369
    if (state.lastTx != null) { state.lastTx['cmdTime'] = now() } else { state.lastTx = [:] } // library marker kkossev.commonLib, line 1370
    sendHubCommand(allActions) // library marker kkossev.commonLib, line 1371
    logDebug "sendZigbeeCommands: sent cmd=${cmd}" // library marker kkossev.commonLib, line 1372
} // library marker kkossev.commonLib, line 1373

private String driverVersionAndTimeStamp() { version() + ' ' + timeStamp() + ((_DEBUG) ? ' (debug version!) ' : ' ') + "(${device.getDataValue('model')} ${device.getDataValue('manufacturer')}) (${getModel()} ${location.hub.firmwareVersionString})" } // library marker kkossev.commonLib, line 1375

private String getDeviceInfo() { // library marker kkossev.commonLib, line 1377
    return "model=${device.getDataValue('model')} manufacturer=${device.getDataValue('manufacturer')} destinationEP=${state.destinationEP ?: UNKNOWN} <b>deviceProfile=${state.deviceProfile ?: UNKNOWN}</b>" // library marker kkossev.commonLib, line 1378
} // library marker kkossev.commonLib, line 1379

public String getDestinationEP() {    // [destEndpoint:safeToInt(getDestinationEP())] // library marker kkossev.commonLib, line 1381
    return state.destinationEP ?: device.endpointId ?: '01' // library marker kkossev.commonLib, line 1382
} // library marker kkossev.commonLib, line 1383

//@CompileStatic // library marker kkossev.commonLib, line 1385
public void checkDriverVersion(final Map stateCopy) { // library marker kkossev.commonLib, line 1386
    if (stateCopy.driverVersion == null || driverVersionAndTimeStamp() != stateCopy.driverVersion) { // library marker kkossev.commonLib, line 1387
        logDebug "checkDriverVersion: updating the settings from the current driver version ${stateCopy.driverVersion} to the new version ${driverVersionAndTimeStamp()}" // library marker kkossev.commonLib, line 1388
        sendInfoEvent("Updated to version ${driverVersionAndTimeStamp()} from version ${stateCopy.driverVersion ?: 'unknown'}") // library marker kkossev.commonLib, line 1389
        state.driverVersion = driverVersionAndTimeStamp() // library marker kkossev.commonLib, line 1390
        initializeVars(false) // library marker kkossev.commonLib, line 1391
        updateTuyaVersion() // library marker kkossev.commonLib, line 1392
        updateAqaraVersion() // library marker kkossev.commonLib, line 1393
        if (this.respondsTo('customcheckDriverVersion')) { customcheckDriverVersion(stateCopy) } // library marker kkossev.commonLib, line 1394
    } // library marker kkossev.commonLib, line 1395
    if (state.states == null) { state.states = [:] } ; if (state.lastRx == null) { state.lastRx = [:] } ; if (state.lastTx == null) { state.lastTx = [:] } ; if (state.stats  == null) { state.stats =  [:] } // library marker kkossev.commonLib, line 1396
} // library marker kkossev.commonLib, line 1397

// credits @thebearmay // library marker kkossev.commonLib, line 1399
String getModel() { // library marker kkossev.commonLib, line 1400
    try { // library marker kkossev.commonLib, line 1401
        /* groovylint-disable-next-line UnnecessaryGetter, UnusedVariable */ // library marker kkossev.commonLib, line 1402
        String model = getHubVersion() // requires >=2.2.8.141 // library marker kkossev.commonLib, line 1403
    } catch (ignore) { // library marker kkossev.commonLib, line 1404
        try { // library marker kkossev.commonLib, line 1405
            httpGet("http://${location.hub.localIP}:8080/api/hubitat.xml") { res -> // library marker kkossev.commonLib, line 1406
                model = res.data.device.modelName // library marker kkossev.commonLib, line 1407
                return model // library marker kkossev.commonLib, line 1408
            } // library marker kkossev.commonLib, line 1409
        } catch (ignore_again) { // library marker kkossev.commonLib, line 1410
            return '' // library marker kkossev.commonLib, line 1411
        } // library marker kkossev.commonLib, line 1412
    } // library marker kkossev.commonLib, line 1413
} // library marker kkossev.commonLib, line 1414

// credits @thebearmay // library marker kkossev.commonLib, line 1416
boolean isCompatible(Integer minLevel) { //check to see if the hub version meets the minimum requirement ( 7 or 8 ) // library marker kkossev.commonLib, line 1417
    String model = getModel()            // <modelName>Rev C-7</modelName> // library marker kkossev.commonLib, line 1418
    String[] tokens = model.split('-') // library marker kkossev.commonLib, line 1419
    String revision = tokens.last() // library marker kkossev.commonLib, line 1420
    return (Integer.parseInt(revision) >= minLevel) // library marker kkossev.commonLib, line 1421
} // library marker kkossev.commonLib, line 1422

void deleteAllStatesAndJobs() { // library marker kkossev.commonLib, line 1424
    state.clear()    // clear all states // library marker kkossev.commonLib, line 1425
    unschedule() // library marker kkossev.commonLib, line 1426
    device.deleteCurrentState('*') // library marker kkossev.commonLib, line 1427
    device.deleteCurrentState('') // library marker kkossev.commonLib, line 1428

    log.info "${device.displayName} jobs and states cleared. HE hub is ${getHubVersion()}, version is ${location.hub.firmwareVersionString}" // library marker kkossev.commonLib, line 1430
} // library marker kkossev.commonLib, line 1431

void resetStatistics() { // library marker kkossev.commonLib, line 1433
    runIn(1, 'resetStats') // library marker kkossev.commonLib, line 1434
    sendInfoEvent('Statistics are reset. Refresh the web page') // library marker kkossev.commonLib, line 1435
} // library marker kkossev.commonLib, line 1436

// called from initializeVars(true) and resetStatistics() // library marker kkossev.commonLib, line 1438
void resetStats() { // library marker kkossev.commonLib, line 1439
    logDebug 'resetStats...' // library marker kkossev.commonLib, line 1440
    state.stats = [:] ; state.states = [:] ; state.lastRx = [:] ; state.lastTx = [:] ; state.health = [:] // library marker kkossev.commonLib, line 1441
    if (this.respondsTo('groupsLibVersion')) { state.zigbeeGroups = [:] } // library marker kkossev.commonLib, line 1442
    state.stats.rxCtr = 0 ; state.stats.txCtr = 0 // library marker kkossev.commonLib, line 1443
    state.states['isDigital'] = false ; state.states['isRefresh'] = false ; state.states['isPing'] = false // library marker kkossev.commonLib, line 1444
    state.health['offlineCtr'] = 0 ; state.health['checkCtr3'] = 0 // library marker kkossev.commonLib, line 1445
    if (this.respondsTo('customResetStats')) { customResetStats() } // library marker kkossev.commonLib, line 1446
    logInfo 'statistics reset!' // library marker kkossev.commonLib, line 1447
} // library marker kkossev.commonLib, line 1448

void initializeVars( boolean fullInit = false ) { // library marker kkossev.commonLib, line 1450
    logDebug "InitializeVars()... fullInit = ${fullInit}" // library marker kkossev.commonLib, line 1451
    if (fullInit == true ) { // library marker kkossev.commonLib, line 1452
        state.clear() // library marker kkossev.commonLib, line 1453
        unschedule() // library marker kkossev.commonLib, line 1454
        resetStats() // library marker kkossev.commonLib, line 1455
        if (this.respondsTo('setDeviceNameAndProfile')) { setDeviceNameAndProfile() } // library marker kkossev.commonLib, line 1456
        //state.comment = 'Works with Tuya Zigbee Devices' // library marker kkossev.commonLib, line 1457
        logInfo 'all states and scheduled jobs cleared!' // library marker kkossev.commonLib, line 1458
        state.driverVersion = driverVersionAndTimeStamp() // library marker kkossev.commonLib, line 1459
        logInfo "DEVICE_TYPE = ${DEVICE_TYPE}" // library marker kkossev.commonLib, line 1460
        state.deviceType = DEVICE_TYPE // library marker kkossev.commonLib, line 1461
        sendInfoEvent('Initialized') // library marker kkossev.commonLib, line 1462
    } // library marker kkossev.commonLib, line 1463

    if (state.stats == null)  { state.stats  = [:] } // library marker kkossev.commonLib, line 1465
    if (state.states == null) { state.states = [:] } // library marker kkossev.commonLib, line 1466
    if (state.lastRx == null) { state.lastRx = [:] } // library marker kkossev.commonLib, line 1467
    if (state.lastTx == null) { state.lastTx = [:] } // library marker kkossev.commonLib, line 1468
    if (state.health == null) { state.health = [:] } // library marker kkossev.commonLib, line 1469

    if (fullInit || settings?.txtEnable == null) { device.updateSetting('txtEnable', true) } // library marker kkossev.commonLib, line 1471
    if (fullInit || settings?.logEnable == null) { device.updateSetting('logEnable', DEFAULT_DEBUG_LOGGING ?: false) } // library marker kkossev.commonLib, line 1472
    if (fullInit || settings?.traceEnable == null) { device.updateSetting('traceEnable', false) } // library marker kkossev.commonLib, line 1473
    if (fullInit || settings?.advancedOptions == null) { device.updateSetting('advancedOptions', [value:false, type:'bool']) } // library marker kkossev.commonLib, line 1474
    if (fullInit || settings?.healthCheckMethod == null) { device.updateSetting('healthCheckMethod', [value: HealthcheckMethodOpts.defaultValue.toString(), type: 'enum']) } // library marker kkossev.commonLib, line 1475
    if (fullInit || settings?.healthCheckInterval == null) { device.updateSetting('healthCheckInterval', [value: HealthcheckIntervalOpts.defaultValue.toString(), type: 'enum']) } // library marker kkossev.commonLib, line 1476
    if (fullInit || settings?.ignoreDuplicatedZigbeeMessages == null) { device.updateSetting('ignoreDuplicatedZigbeeMessages', false) } // library marker kkossev.commonLib, line 1477
    if (fullInit || settings?.voltageToPercent == null) { device.updateSetting('voltageToPercent', false) } // library marker kkossev.commonLib, line 1478

    if (device.currentValue('healthStatus') == null) { sendHealthStatusEvent('unknown') } // library marker kkossev.commonLib, line 1480

    // common libraries initialization // library marker kkossev.commonLib, line 1482
    executeCustomHandler('batteryInitializeVars', fullInit)     // added 07/06/2024 // library marker kkossev.commonLib, line 1483
    executeCustomHandler('motionInitializeVars', fullInit)      // added 07/06/2024 // library marker kkossev.commonLib, line 1484
    executeCustomHandler('groupsInitializeVars', fullInit) // library marker kkossev.commonLib, line 1485
    executeCustomHandler('illuminanceInitializeVars', fullInit) // library marker kkossev.commonLib, line 1486
    executeCustomHandler('onOfInitializeVars', fullInit) // library marker kkossev.commonLib, line 1487
    executeCustomHandler('energyInitializeVars', fullInit) // library marker kkossev.commonLib, line 1488
    // // library marker kkossev.commonLib, line 1489
    executeCustomHandler('deviceProfileInitializeVars', fullInit)   // must be before the other deviceProfile initialization handlers! // library marker kkossev.commonLib, line 1490
    executeCustomHandler('initEventsDeviceProfile', fullInit)   // added 07/06/2024 // library marker kkossev.commonLib, line 1491
    // // library marker kkossev.commonLib, line 1492
    // custom device driver specific initialization should be at the end // library marker kkossev.commonLib, line 1493
    executeCustomHandler('customInitializeVars', fullInit) // library marker kkossev.commonLib, line 1494
    executeCustomHandler('customCreateChildDevices', fullInit) // library marker kkossev.commonLib, line 1495
    executeCustomHandler('customInitEvents', fullInit) // library marker kkossev.commonLib, line 1496

    final String mm = device.getDataValue('model') // library marker kkossev.commonLib, line 1498
    if (mm != null) { logTrace " model = ${mm}" } // library marker kkossev.commonLib, line 1499
    else { logWarn ' Model not found, please re-pair the device!' } // library marker kkossev.commonLib, line 1500
    final String ep = device.getEndpointId() // library marker kkossev.commonLib, line 1501
    if ( ep  != null) { // library marker kkossev.commonLib, line 1502
        //state.destinationEP = ep // library marker kkossev.commonLib, line 1503
        logTrace " destinationEP = ${ep}" // library marker kkossev.commonLib, line 1504
    } // library marker kkossev.commonLib, line 1505
    else { // library marker kkossev.commonLib, line 1506
        logWarn ' Destination End Point not found, please re-pair the device!' // library marker kkossev.commonLib, line 1507
        //state.destinationEP = "01"    // fallback // library marker kkossev.commonLib, line 1508
    } // library marker kkossev.commonLib, line 1509
} // library marker kkossev.commonLib, line 1510

// not used!? // library marker kkossev.commonLib, line 1512
void setDestinationEP() { // library marker kkossev.commonLib, line 1513
    String ep = device.getEndpointId() // library marker kkossev.commonLib, line 1514
    if (ep != null && ep != 'F2') { state.destinationEP = ep ; logDebug "setDestinationEP() destinationEP = ${state.destinationEP}" } // library marker kkossev.commonLib, line 1515
    else { logWarn "setDestinationEP() Destination End Point not found or invalid(${ep}), activating the F2 bug patch!" ; state.destinationEP = '01' }   // fallback EP // library marker kkossev.commonLib, line 1516
} // library marker kkossev.commonLib, line 1517

void logDebug(final String msg) { if (settings?.logEnable)   { log.debug "${device.displayName} " + msg } } // library marker kkossev.commonLib, line 1519
void logInfo(final String msg)  { if (settings?.txtEnable)   { log.info  "${device.displayName} " + msg } } // library marker kkossev.commonLib, line 1520
void logWarn(final String msg)  { if (settings?.logEnable)   { log.warn  "${device.displayName} " + msg } } // library marker kkossev.commonLib, line 1521
void logTrace(final String msg) { if (settings?.traceEnable) { log.trace "${device.displayName} " + msg } } // library marker kkossev.commonLib, line 1522
void logError(final String msg) { if (settings?.txtEnable)   { log.error "${device.displayName} " + msg } } // library marker kkossev.commonLib, line 1523

// _DEBUG mode only // library marker kkossev.commonLib, line 1525
void getAllProperties() { // library marker kkossev.commonLib, line 1526
    log.trace 'Properties:' ; device.properties.each { it -> log.debug it } // library marker kkossev.commonLib, line 1527
    log.trace 'Settings:' ;  settings.each { it -> log.debug "${it.key} =  ${it.value}" }    // https://community.hubitat.com/t/how-do-i-get-the-datatype-for-an-app-setting/104228/6?u=kkossev // library marker kkossev.commonLib, line 1528
} // library marker kkossev.commonLib, line 1529

// delete all Preferences // library marker kkossev.commonLib, line 1531
void deleteAllSettings() { // library marker kkossev.commonLib, line 1532
    String preferencesDeleted = '' // library marker kkossev.commonLib, line 1533
    settings.each { it -> preferencesDeleted += "${it.key} (${it.value}), " ; device.removeSetting("${it.key}") } // library marker kkossev.commonLib, line 1534
    logDebug "Deleted settings: ${preferencesDeleted}" // library marker kkossev.commonLib, line 1535
    logInfo  'All settings (preferences) DELETED' // library marker kkossev.commonLib, line 1536
} // library marker kkossev.commonLib, line 1537

// delete all attributes // library marker kkossev.commonLib, line 1539
void deleteAllCurrentStates() { // library marker kkossev.commonLib, line 1540
    String attributesDeleted = '' // library marker kkossev.commonLib, line 1541
    device.properties.supportedAttributes.each { it -> attributesDeleted += "${it}, " ; device.deleteCurrentState("$it") } // library marker kkossev.commonLib, line 1542
    logDebug "Deleted attributes: ${attributesDeleted}" ; logInfo 'All current states (attributes) DELETED' // library marker kkossev.commonLib, line 1543
} // library marker kkossev.commonLib, line 1544

// delete all State Variables // library marker kkossev.commonLib, line 1546
void deleteAllStates() { // library marker kkossev.commonLib, line 1547
    String stateDeleted = '' // library marker kkossev.commonLib, line 1548
    state.each { it -> stateDeleted += "${it.key}, " } // library marker kkossev.commonLib, line 1549
    state.clear() // library marker kkossev.commonLib, line 1550
    logDebug "Deleted states: ${stateDeleted}" ; logInfo 'All States DELETED' // library marker kkossev.commonLib, line 1551
} // library marker kkossev.commonLib, line 1552

void deleteAllScheduledJobs() { // library marker kkossev.commonLib, line 1554
    unschedule() ; logInfo 'All scheduled jobs DELETED' // library marker kkossev.commonLib, line 1555
} // library marker kkossev.commonLib, line 1556

void deleteAllChildDevices() { // library marker kkossev.commonLib, line 1558
    getChildDevices().each { child -> log.info "${device.displayName} Deleting ${child.deviceNetworkId}" ; deleteChildDevice(child.deviceNetworkId) } // library marker kkossev.commonLib, line 1559
    sendInfoEvent 'All child devices DELETED' // library marker kkossev.commonLib, line 1560
} // library marker kkossev.commonLib, line 1561

void testParse(String par) { // library marker kkossev.commonLib, line 1563
    //read attr - raw: DF8D0104020A000029280A, dni: DF8D, endpoint: 01, cluster: 0402, size: 0A, attrId: 0000, encoding: 29, command: 0A, value: 280A // library marker kkossev.commonLib, line 1564
    log.trace '------------------------------------------------------' // library marker kkossev.commonLib, line 1565
    log.warn "testParse - <b>START</b> (${par})" // library marker kkossev.commonLib, line 1566
    parse(par) // library marker kkossev.commonLib, line 1567
    log.warn "testParse -   <b>END</b> (${par})" // library marker kkossev.commonLib, line 1568
    log.trace '------------------------------------------------------' // library marker kkossev.commonLib, line 1569
} // library marker kkossev.commonLib, line 1570

Object testJob() { // library marker kkossev.commonLib, line 1572
    log.warn 'test job executed' // library marker kkossev.commonLib, line 1573
} // library marker kkossev.commonLib, line 1574

/** // library marker kkossev.commonLib, line 1576
 * Calculates and returns the cron expression // library marker kkossev.commonLib, line 1577
 * @param timeInSeconds interval in seconds // library marker kkossev.commonLib, line 1578
 */ // library marker kkossev.commonLib, line 1579
String getCron(int timeInSeconds) { // library marker kkossev.commonLib, line 1580
    //schedule("${rnd.nextInt(59)} ${rnd.nextInt(9)}/${intervalMins} * ? * * *", 'ping') // library marker kkossev.commonLib, line 1581
    // TODO: runEvery1Minute runEvery5Minutes runEvery10Minutes runEvery15Minutes runEvery30Minutes runEvery1Hour runEvery3Hours // library marker kkossev.commonLib, line 1582
    final Random rnd = new Random() // library marker kkossev.commonLib, line 1583
    int minutes = (timeInSeconds / 60 ) as int // library marker kkossev.commonLib, line 1584
    int  hours = (minutes / 60 ) as int // library marker kkossev.commonLib, line 1585
    if (hours > 23) { hours = 23 } // library marker kkossev.commonLib, line 1586
    String cron // library marker kkossev.commonLib, line 1587
    if (timeInSeconds < 60) { cron = "*/$timeInSeconds * * * * ? *" } // library marker kkossev.commonLib, line 1588
    else { // library marker kkossev.commonLib, line 1589
        if (minutes < 60) {   cron = "${rnd.nextInt(59)} ${rnd.nextInt(9)}/$minutes * ? * *" } // library marker kkossev.commonLib, line 1590
        else {                cron = "${rnd.nextInt(59)} ${rnd.nextInt(59)} */$hours ? * *"  } // library marker kkossev.commonLib, line 1591
    } // library marker kkossev.commonLib, line 1592
    return cron // library marker kkossev.commonLib, line 1593
} // library marker kkossev.commonLib, line 1594

// credits @thebearmay // library marker kkossev.commonLib, line 1596
String formatUptime() { // library marker kkossev.commonLib, line 1597
    return formatTime(location.hub.uptime) // library marker kkossev.commonLib, line 1598
} // library marker kkossev.commonLib, line 1599

String formatTime(int timeInSeconds) { // library marker kkossev.commonLib, line 1601
    if (timeInSeconds == null) { return UNKNOWN } // library marker kkossev.commonLib, line 1602
    int days = (timeInSeconds / 86400).toInteger() // library marker kkossev.commonLib, line 1603
    int hours = ((timeInSeconds % 86400) / 3600).toInteger() // library marker kkossev.commonLib, line 1604
    int minutes = ((timeInSeconds % 3600) / 60).toInteger() // library marker kkossev.commonLib, line 1605
    int seconds = (timeInSeconds % 60).toInteger() // library marker kkossev.commonLib, line 1606
    return "${days}d ${hours}h ${minutes}m ${seconds}s" // library marker kkossev.commonLib, line 1607
} // library marker kkossev.commonLib, line 1608

boolean isTuya() { // library marker kkossev.commonLib, line 1610
    if (!device) { return true }    // fallback - added 04/03/2024 // library marker kkossev.commonLib, line 1611
    String model = device.getDataValue('model') // library marker kkossev.commonLib, line 1612
    String manufacturer = device.getDataValue('manufacturer') // library marker kkossev.commonLib, line 1613
    /* groovylint-disable-next-line UnnecessaryTernaryExpression */ // library marker kkossev.commonLib, line 1614
    return ((model?.startsWith('TS') && manufacturer?.startsWith('_T')) || model == 'HOBEIAN') ? true : false // library marker kkossev.commonLib, line 1615
} // library marker kkossev.commonLib, line 1616

void updateTuyaVersion() { // library marker kkossev.commonLib, line 1618
    if (!isTuya()) { logTrace 'not Tuya' ; return } // library marker kkossev.commonLib, line 1619
    final String application = device.getDataValue('application') // library marker kkossev.commonLib, line 1620
    if (application != null) { // library marker kkossev.commonLib, line 1621
        Integer ver // library marker kkossev.commonLib, line 1622
        try { ver = zigbee.convertHexToInt(application) } // library marker kkossev.commonLib, line 1623
        catch (e) { logWarn "exception caught while converting application version ${application} to tuyaVersion"; return } // library marker kkossev.commonLib, line 1624
        final String str = ((ver & 0xC0) >> 6).toString() + '.' + ((ver & 0x30) >> 4).toString() + '.' + (ver & 0x0F).toString() // library marker kkossev.commonLib, line 1625
        if (device.getDataValue('tuyaVersion') != str) { // library marker kkossev.commonLib, line 1626
            device.updateDataValue('tuyaVersion', str) // library marker kkossev.commonLib, line 1627
            logInfo "tuyaVersion set to $str" // library marker kkossev.commonLib, line 1628
        } // library marker kkossev.commonLib, line 1629
    } // library marker kkossev.commonLib, line 1630
} // library marker kkossev.commonLib, line 1631

boolean isAqara() { return device.getDataValue('model')?.startsWith('lumi') ?: false } // library marker kkossev.commonLib, line 1633

void updateAqaraVersion() { // library marker kkossev.commonLib, line 1635
    if (!isAqara()) { logTrace 'not Aqara' ; return } // library marker kkossev.commonLib, line 1636
    String application = device.getDataValue('application') // library marker kkossev.commonLib, line 1637
    if (application != null) { // library marker kkossev.commonLib, line 1638
        String str = '0.0.0_' + String.format('%04d', zigbee.convertHexToInt(application.take(2))) // library marker kkossev.commonLib, line 1639
        if (device.getDataValue('aqaraVersion') != str) { // library marker kkossev.commonLib, line 1640
            device.updateDataValue('aqaraVersion', str) // library marker kkossev.commonLib, line 1641
            logInfo "aqaraVersion set to $str" // library marker kkossev.commonLib, line 1642
        } // library marker kkossev.commonLib, line 1643
    } // library marker kkossev.commonLib, line 1644
} // library marker kkossev.commonLib, line 1645

String unix2formattedDate(Long unixTime) { // library marker kkossev.commonLib, line 1647
    try { // library marker kkossev.commonLib, line 1648
        if (unixTime == null) { return null } // library marker kkossev.commonLib, line 1649
        /* groovylint-disable-next-line NoJavaUtilDate */ // library marker kkossev.commonLib, line 1650
        Date date = new Date(unixTime.toLong()) // library marker kkossev.commonLib, line 1651
        return date.format('yyyy-MM-dd HH:mm:ss.SSS', location.timeZone) // library marker kkossev.commonLib, line 1652
    } catch (e) { // library marker kkossev.commonLib, line 1653
        logDebug "Error formatting date: ${e.message}. Returning current time instead." // library marker kkossev.commonLib, line 1654
        return new Date().format('yyyy-MM-dd HH:mm:ss.SSS', location.timeZone) // library marker kkossev.commonLib, line 1655
    } // library marker kkossev.commonLib, line 1656
} // library marker kkossev.commonLib, line 1657

Long formattedDate2unix(String formattedDate) { // library marker kkossev.commonLib, line 1659
    try { // library marker kkossev.commonLib, line 1660
        if (formattedDate == null) { return null } // library marker kkossev.commonLib, line 1661
        Date date = Date.parse('yyyy-MM-dd HH:mm:ss.SSS', formattedDate) // library marker kkossev.commonLib, line 1662
        return date.getTime() // library marker kkossev.commonLib, line 1663
    } catch (e) { // library marker kkossev.commonLib, line 1664
        logDebug "Error parsing formatted date: ${formattedDate}. Returning current time instead." // library marker kkossev.commonLib, line 1665
        return now() // library marker kkossev.commonLib, line 1666
    } // library marker kkossev.commonLib, line 1667
} // library marker kkossev.commonLib, line 1668

static String timeToHMS(final int time) { // library marker kkossev.commonLib, line 1670
    int hours = (time / 3600) as int // library marker kkossev.commonLib, line 1671
    int minutes = ((time % 3600) / 60) as int // library marker kkossev.commonLib, line 1672
    int seconds = time % 60 // library marker kkossev.commonLib, line 1673
    return "${hours}h ${minutes}m ${seconds}s" // library marker kkossev.commonLib, line 1674
} // library marker kkossev.commonLib, line 1675

// ~~~~~ end include (144) kkossev.commonLib ~~~~~

// ~~~~~ start include (197) kkossev.deviceProfileLibV4 ~~~~~
/* groovylint-disable CompileStatic, CouldBeSwitchStatement, DuplicateListLiteral, DuplicateNumberLiteral, DuplicateStringLiteral, ImplicitClosureParameter, ImplicitReturnStatement, Instanceof, LineLength, MethodCount, MethodSize, NestedBlockDepth, NoDouble, NoFloat, NoWildcardImports, ParameterName, PublicMethodsBeforeNonPublicMethods, UnnecessaryElseStatement, UnnecessaryGetter, UnnecessaryPublicModifier, UnnecessarySetter, UnusedImport */ // library marker kkossev.deviceProfileLibV4, line 1
library( // library marker kkossev.deviceProfileLibV4, line 2
    base: 'driver', author: 'Krassimir Kossev', category: 'zigbee', description: 'Device Profile Library', name: 'deviceProfileLibV4', namespace: 'kkossev', // library marker kkossev.deviceProfileLibV4, line 3
    importUrl: 'https://raw.githubusercontent.com/kkossev/Hubitat/refs/heads/development/Libraries/deviceProfileLib.groovy', documentationLink: 'https://github.com/kkossev/Hubitat/wiki/libraries-deviceProfileLib', // library marker kkossev.deviceProfileLibV4, line 4
    version: '4.1.3' // library marker kkossev.deviceProfileLibV4, line 5
) // library marker kkossev.deviceProfileLibV4, line 6
/* // library marker kkossev.deviceProfileLibV4, line 7
 *  Device Profile Library V4 // library marker kkossev.deviceProfileLibV4, line 8
 * // library marker kkossev.deviceProfileLibV4, line 9
 *  Licensed Virtual the Apache License, Version 2.0 (the "License"); you may not use this file except // library marker kkossev.deviceProfileLibV4, line 10
 *  in compliance with the License. You may obtain a copy of the License at: // library marker kkossev.deviceProfileLibV4, line 11
 * // library marker kkossev.deviceProfileLibV4, line 12
 *      http://www.apache.org/licenses/LICENSE-2.0 // library marker kkossev.deviceProfileLibV4, line 13
 * // library marker kkossev.deviceProfileLibV4, line 14
 *  Unless required by applicable law or agreed to in writing, software distributed under the License is distributed // library marker kkossev.deviceProfileLibV4, line 15
 *  on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License // library marker kkossev.deviceProfileLibV4, line 16
 *  for the specific language governing permissions and limitations under the License. // library marker kkossev.deviceProfileLibV4, line 17
 * // library marker kkossev.deviceProfileLibV4, line 18
 * ver. 1.0.0  2023-11-04 kkossev  - added deviceProfileLib (based on Tuya 4 In 1 driver) // library marker kkossev.deviceProfileLibV4, line 19
 * ................................... // library marker kkossev.deviceProfileLibV4, line 20
 * ver. 3.5.0  2025-08-14 kkossev  - zclWriteAttribute() support for forced destinationEndpoint in the attributes map // library marker kkossev.deviceProfileLibV4, line 21
 * ver. 4.0.0  2025-09-03 kkossev  - deviceProfileV4 BRANCH created; deviceProfilesV2 support is dropped;  // library marker kkossev.deviceProfileLibV4, line 22
 * ver. 4.0.1  2025-09-15 kkossev  - added debug commands to sendCommand();  // library marker kkossev.deviceProfileLibV4, line 23
 * ver. 4.0.2  2025-09-18 kkossev  - (deviceProfileV4 branch) cooldown timer is started on JSON local storage read or parsing error; // library marker kkossev.deviceProfileLibV4, line 24
 * ver. 4.1.0  2025-10-12 kkossev  - (development branch) zclWriteAttribute delay default is 150ms if tuyaDelay not defined in the device profile; // library marker kkossev.deviceProfileLibV4, line 25
 * ver. 4.1.1  2026-06-28 kkossev  - add ignoreSSLIssues=true for HTTPS profile JSON downloads; // library marker kkossev.deviceProfileLibV4, line 26
 * ver. 4.1.2  2026-07-09 kkossev  - fixed forceDisposeV4Profiles() log message; standardized custom profile filename state key to 'customJSONFilename'; removed stale 'customFilename' key on revert to standard profiles; // library marker kkossev.deviceProfileLibV4, line 27
 *                                   fixed clearProfilesCache() not resetting cooldown flag, causing loadStandardProfilesFromGitHub() to fail after a prior load error; fixed wrong log prefix in downloadFromGitHubAndSaveToHE(); // library marker kkossev.deviceProfileLibV4, line 28
 * ver. 4.1.3  2026-12-26 kkossev  - (development branch) fixed the first manual Device Profile change being ignored after auto-detection; // library marker kkossev.deviceProfileLibV4, line 29
 * // library marker kkossev.deviceProfileLibV4, line 30
 *                                   TODO - updateStateUnknownDPs() from the earlier versions of 4 in 1 driver // library marker kkossev.deviceProfileLibV4, line 31
 * // library marker kkossev.deviceProfileLibV4, line 32
*/ // library marker kkossev.deviceProfileLibV4, line 33

static String deviceProfileLibVersion()   { '4.1.3' } // library marker kkossev.deviceProfileLibV4, line 35
static String deviceProfileLibStamp() { '2026/12/26 10:56 PM' } // library marker kkossev.deviceProfileLibV4, line 36
import groovy.json.* // library marker kkossev.deviceProfileLibV4, line 37
import groovy.transform.Field // library marker kkossev.deviceProfileLibV4, line 38
import hubitat.zigbee.clusters.iaszone.ZoneStatus // library marker kkossev.deviceProfileLibV4, line 39
import hubitat.zigbee.zcl.DataType // library marker kkossev.deviceProfileLibV4, line 40
import java.util.concurrent.ConcurrentHashMap // library marker kkossev.deviceProfileLibV4, line 41

import groovy.transform.CompileStatic // library marker kkossev.deviceProfileLibV4, line 43

@Field static  Map g_deviceProfilesV4 = [:] // library marker kkossev.deviceProfileLibV4, line 45
@Field static  boolean g_profilesLoading = false // library marker kkossev.deviceProfileLibV4, line 46
@Field static  boolean g_profilesLoaded = false // library marker kkossev.deviceProfileLibV4, line 47
@Field static  Map g_deviceFingerprintsV4 = [:] // library marker kkossev.deviceProfileLibV4, line 48
@Field static  Map g_currentProfilesV4 = [:]            // Key: device?.deviceNetworkId, Value: complete profile data // library marker kkossev.deviceProfileLibV4, line 49
@Field static  Map g_customProfilesV4 = [:]             // Key: device?.deviceNetworkId, Value: custom profiles for THIS device only // library marker kkossev.deviceProfileLibV4, line 50
@Field static  long g_loadProfilesCooldownUntil = 0L // library marker kkossev.deviceProfileLibV4, line 51
@Field static  int LOAD_PROFILES_COOLDOWN_MS = 30000  // 30 seconds cooldown to prevent multiple profile loading within short time // library marker kkossev.deviceProfileLibV4, line 52


metadata { // library marker kkossev.deviceProfileLibV4, line 55
    // no capabilities // library marker kkossev.deviceProfileLibV4, line 56
    attribute 'customJSON', 'string'        // Custom JSON profile filename (if loaded) // library marker kkossev.deviceProfileLibV4, line 57
    /* // library marker kkossev.deviceProfileLibV4, line 58
    // copy the following commands to the main driver, if needed // library marker kkossev.deviceProfileLibV4, line 59
    command 'sendCommand', [ // library marker kkossev.deviceProfileLibV4, line 60
        [name:'command', type: 'STRING', description: '▶️ Run one of the commands supported by this device profile • Leave empty to list the valid names in the log', constraints: ['STRING']], // library marker kkossev.deviceProfileLibV4, line 61
        [name:'val',     type: 'STRING', description: 'Optional value, needed only by some commands', constraints: ['STRING']] // library marker kkossev.deviceProfileLibV4, line 62
    ] // library marker kkossev.deviceProfileLibV4, line 63
    command 'setPar', [ // library marker kkossev.deviceProfileLibV4, line 64
            [name:'par', type: 'STRING', description: '🎛️ Set a device profile preference and write it to the device • Leave empty to list the valid parameter names in the log', constraints: ['STRING']], // library marker kkossev.deviceProfileLibV4, line 65
            [name:'val', type: 'STRING', description: 'Leave empty to see the allowed range or values for that parameter', constraints: ['STRING']] // library marker kkossev.deviceProfileLibV4, line 66
    ] // library marker kkossev.deviceProfileLibV4, line 67
    */ // library marker kkossev.deviceProfileLibV4, line 68

    preferences { // library marker kkossev.deviceProfileLibV4, line 70
        if (device) { // library marker kkossev.deviceProfileLibV4, line 71
            // itterate over DEVICE.preferences map and inputIt all // library marker kkossev.deviceProfileLibV4, line 72
            if (DEVICE != null && DEVICE?.preferences != null && DEVICE?.preferences != [:] && DEVICE?.device?.isDepricated != true) { // library marker kkossev.deviceProfileLibV4, line 73
                (DEVICE?.preferences).each { key, value -> // library marker kkossev.deviceProfileLibV4, line 74
                    Map inputMap = inputIt(key) // library marker kkossev.deviceProfileLibV4, line 75
                    if (inputMap != null && inputMap != [:]) { // library marker kkossev.deviceProfileLibV4, line 76
                        input inputMap // library marker kkossev.deviceProfileLibV4, line 77
                    } // library marker kkossev.deviceProfileLibV4, line 78
                } // library marker kkossev.deviceProfileLibV4, line 79
            } // library marker kkossev.deviceProfileLibV4, line 80
            input(name: 'forcedProfile', type: 'enum', title: '<b>⚠️ Device Profile</b>', description: 'Which set of datapoints, attributes and preferences this driver uses for your device. Matched automatically from the model and manufacturer when the device is paired.<br>Change it manually only if your device was not recognized - the wrong profile stops it working correctly.<br>After changing the profile, pair the device again to your hub, without deleting it! Otherwise the new configuration will never reach a battery-powered "sleepy" device.',  options: getDeviceProfilesMap()) // library marker kkossev.deviceProfileLibV4, line 81
            // Note: Custom JSON profiles are now managed via loadCustomProfiles() command, not preferences // library marker kkossev.deviceProfileLibV4, line 82
        } // library marker kkossev.deviceProfileLibV4, line 83
    } // library marker kkossev.deviceProfileLibV4, line 84

} // library marker kkossev.deviceProfileLibV4, line 86

private boolean is2in1() { return getDeviceProfile().startsWith('TS0601_2IN1')  }   // patch! // library marker kkossev.deviceProfileLibV4, line 88

public String  getDeviceProfile()       { state?.deviceProfile ?: 'UNKNOWN' } // library marker kkossev.deviceProfileLibV4, line 90
public Map     getDEVICE()              {  // library marker kkossev.deviceProfileLibV4, line 91
    // Use V4 approach only. Backward compatibility with V3 is dropped // library marker kkossev.deviceProfileLibV4, line 92
    if (this.hasProperty('g_currentProfilesV4')) { // library marker kkossev.deviceProfileLibV4, line 93
        ensureCurrentProfileLoaded() // library marker kkossev.deviceProfileLibV4, line 94
        return getCurrentDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 95
    }  // library marker kkossev.deviceProfileLibV4, line 96
    return [:] // library marker kkossev.deviceProfileLibV4, line 97
} // library marker kkossev.deviceProfileLibV4, line 98

// ---- V4 Profile Management Methods ---- // library marker kkossev.deviceProfileLibV4, line 100

/** // library marker kkossev.deviceProfileLibV4, line 102
 * Gets the current device's profile data from g_currentProfilesV4 map // library marker kkossev.deviceProfileLibV4, line 103
 * Falls back to g_deviceProfilesV4 if g_currentProfilesV4 entry doesn't exist // library marker kkossev.deviceProfileLibV4, line 104
 * @return Map containing the device profile data // library marker kkossev.deviceProfileLibV4, line 105
 */ // library marker kkossev.deviceProfileLibV4, line 106
private Map getCurrentDeviceProfile() { // library marker kkossev.deviceProfileLibV4, line 107
    if (!this.hasProperty('g_currentProfilesV4') || g_currentProfilesV4 == null) {  // library marker kkossev.deviceProfileLibV4, line 108
        return [:]  // NO fallback to V3 method // library marker kkossev.deviceProfileLibV4, line 109
    } // library marker kkossev.deviceProfileLibV4, line 110

    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 112
    Map currentProfile = g_currentProfilesV4[dni] // library marker kkossev.deviceProfileLibV4, line 113

    if (currentProfile != null && currentProfile != [:]) { // library marker kkossev.deviceProfileLibV4, line 115
        return currentProfile // library marker kkossev.deviceProfileLibV4, line 116
    } else { // library marker kkossev.deviceProfileLibV4, line 117
        // Profile not loaded yet, use V3 fallback // library marker kkossev.deviceProfileLibV4, line 118
        return [:] // library marker kkossev.deviceProfileLibV4, line 119
    } // library marker kkossev.deviceProfileLibV4, line 120
} // library marker kkossev.deviceProfileLibV4, line 121

/** // library marker kkossev.deviceProfileLibV4, line 123
 * Ensures the current device's profile is loaded in g_currentProfilesV4 // library marker kkossev.deviceProfileLibV4, line 124
 * Should be called before accessing device-specific profile data // library marker kkossev.deviceProfileLibV4, line 125
 */ // library marker kkossev.deviceProfileLibV4, line 126
private void ensureCurrentProfileLoaded() { // library marker kkossev.deviceProfileLibV4, line 127
    if (!this.hasProperty('g_currentProfilesV4')) {  // library marker kkossev.deviceProfileLibV4, line 128
        return  // V4 not available, stick with V3 // library marker kkossev.deviceProfileLibV4, line 129
    } // library marker kkossev.deviceProfileLibV4, line 130
    if (isInCooldown()) { // library marker kkossev.deviceProfileLibV4, line 131
        logTrace "ensureCurrentProfileLoaded: in cooldown period, skipping profile load" // library marker kkossev.deviceProfileLibV4, line 132
        return // library marker kkossev.deviceProfileLibV4, line 133
    } // library marker kkossev.deviceProfileLibV4, line 134

    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 136
    if (!g_currentProfilesV4 || !g_currentProfilesV4.containsKey(dni)) { // library marker kkossev.deviceProfileLibV4, line 137
        populateCurrentProfile(dni) // library marker kkossev.deviceProfileLibV4, line 138
    } // library marker kkossev.deviceProfileLibV4, line 139
} // library marker kkossev.deviceProfileLibV4, line 140

/** // library marker kkossev.deviceProfileLibV4, line 142
 * Returns the appropriate profiles map for this device // library marker kkossev.deviceProfileLibV4, line 143
 * Uses custom profiles if loaded for this device, otherwise standard profiles // library marker kkossev.deviceProfileLibV4, line 144
 * @return Map of device profiles (either custom or standard) // library marker kkossev.deviceProfileLibV4, line 145
 */ // library marker kkossev.deviceProfileLibV4, line 146
private Map getDeviceProfilesSource() { // library marker kkossev.deviceProfileLibV4, line 147
    if (!this.hasProperty('g_customProfilesV4')) { // library marker kkossev.deviceProfileLibV4, line 148
        return g_deviceProfilesV4  // Fallback if custom profiles not available // library marker kkossev.deviceProfileLibV4, line 149
    } // library marker kkossev.deviceProfileLibV4, line 150

    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 152

    // If this device has custom profiles loaded, use them // library marker kkossev.deviceProfileLibV4, line 154
    if (g_customProfilesV4?.containsKey(dni) && g_customProfilesV4[dni] != null) { // library marker kkossev.deviceProfileLibV4, line 155
        logDebug "getDeviceProfilesSource: using CUSTOM profiles for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 156
        return g_customProfilesV4[dni] // library marker kkossev.deviceProfileLibV4, line 157
    } // library marker kkossev.deviceProfileLibV4, line 158

    // Otherwise use standard shared profiles // library marker kkossev.deviceProfileLibV4, line 160
    logTrace "getDeviceProfilesSource: using STANDARD profiles for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 161
    return g_deviceProfilesV4 // library marker kkossev.deviceProfileLibV4, line 162
} // library marker kkossev.deviceProfileLibV4, line 163

/** // library marker kkossev.deviceProfileLibV4, line 165
 * Loads custom profiles from a specific JSON file for a specific device // library marker kkossev.deviceProfileLibV4, line 166
 * @param dni Device Network ID // library marker kkossev.deviceProfileLibV4, line 167
 * @param filename Custom JSON filename // library marker kkossev.deviceProfileLibV4, line 168
 * @return true if loaded successfully, false otherwise // library marker kkossev.deviceProfileLibV4, line 169
 */ // library marker kkossev.deviceProfileLibV4, line 170
private boolean loadCustomProfilesForDevice(String dni, String filename) { // library marker kkossev.deviceProfileLibV4, line 171
    logDebug "loadCustomProfilesForDevice: loading ${filename} for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 172

    try { // library marker kkossev.deviceProfileLibV4, line 174
        // Read custom JSON file // library marker kkossev.deviceProfileLibV4, line 175
        def data = readFile(filename) // library marker kkossev.deviceProfileLibV4, line 176
        if (data == null) { // library marker kkossev.deviceProfileLibV4, line 177
            logWarn "loadCustomProfilesForDevice: failed to read ${filename}" // library marker kkossev.deviceProfileLibV4, line 178
            return false // library marker kkossev.deviceProfileLibV4, line 179
        } // library marker kkossev.deviceProfileLibV4, line 180

        // Parse JSON // library marker kkossev.deviceProfileLibV4, line 182
        def jsonSlurper = new JsonSlurper() // library marker kkossev.deviceProfileLibV4, line 183
        def parsed = jsonSlurper.parseText("${data}") // library marker kkossev.deviceProfileLibV4, line 184

        def customProfiles = parsed?.deviceProfiles // library marker kkossev.deviceProfileLibV4, line 186
        if (!(customProfiles instanceof Map) || customProfiles.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 187
            logWarn "loadCustomProfilesForDevice: no deviceProfiles found in ${filename}" // library marker kkossev.deviceProfileLibV4, line 188
            return false // library marker kkossev.deviceProfileLibV4, line 189
        } // library marker kkossev.deviceProfileLibV4, line 190

        // Store in g_customProfilesV4[dni] // library marker kkossev.deviceProfileLibV4, line 192
        if (g_customProfilesV4 == null) { g_customProfilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 193
        g_customProfilesV4[dni] = customProfiles // library marker kkossev.deviceProfileLibV4, line 194

        // Also store metadata in state // library marker kkossev.deviceProfileLibV4, line 196
        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 197
        state.profilesV4['lastJSONSource'] = 'custom' // library marker kkossev.deviceProfileLibV4, line 198
        state.profilesV4['customJSONFilename'] = filename // library marker kkossev.deviceProfileLibV4, line 199
        state.profilesV4['customVersion'] = parsed?.version ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 200
        state.profilesV4['customTimestamp'] = parsed?.timestamp ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 201
        state.profilesV4['customProfileCount'] = customProfiles.size() // library marker kkossev.deviceProfileLibV4, line 202

        // Send deviceProfileFile attribute event // library marker kkossev.deviceProfileLibV4, line 204
        sendEvent(name: 'deviceProfileFile', value: filename, descriptionText: "Custom profile loaded from ${filename}", type: 'digital') // library marker kkossev.deviceProfileLibV4, line 205

        logInfo "loadCustomProfilesForDevice: loaded ${customProfiles.size()} custom profiles from ${filename} (version: ${parsed?.version}, timestamp: ${parsed?.timestamp})" // library marker kkossev.deviceProfileLibV4, line 207
        return true // library marker kkossev.deviceProfileLibV4, line 208

    } catch (Exception e) { // library marker kkossev.deviceProfileLibV4, line 210
        logError "loadCustomProfilesForDevice: exception loading ${filename}: ${e.message}" // library marker kkossev.deviceProfileLibV4, line 211
        return false // library marker kkossev.deviceProfileLibV4, line 212
    } // library marker kkossev.deviceProfileLibV4, line 213
} // library marker kkossev.deviceProfileLibV4, line 214

/** // library marker kkossev.deviceProfileLibV4, line 216
 * Populates g_currentProfilesV4 entry for the specified device // library marker kkossev.deviceProfileLibV4, line 217
 * Extracts complete profile data from g_deviceProfilesV4 (excluding fingerprints) // library marker kkossev.deviceProfileLibV4, line 218
 * @param dni Device Network ID to use as key // library marker kkossev.deviceProfileLibV4, line 219
 */ // library marker kkossev.deviceProfileLibV4, line 220
private void populateCurrentProfile(String dni) { // library marker kkossev.deviceProfileLibV4, line 221
    logDebug "populateCurrentProfile: populating profile for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 222
    if (!this.hasProperty('g_currentProfilesV4') || !this.hasProperty('g_deviceProfilesV4')) {  // library marker kkossev.deviceProfileLibV4, line 223
        return // library marker kkossev.deviceProfileLibV4, line 224
    } // library marker kkossev.deviceProfileLibV4, line 225

    String profileName = getDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 227
    if (!profileName || profileName == 'UNKNOWN') { // library marker kkossev.deviceProfileLibV4, line 228
        logWarn "populateCurrentProfile: cannot populate profile for ${dni} - profile name is ${profileName}" // library marker kkossev.deviceProfileLibV4, line 229
        return // library marker kkossev.deviceProfileLibV4, line 230
    } // library marker kkossev.deviceProfileLibV4, line 231
    logDebug "ensuring profiles loaded for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 232
    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 233

    Map profiles = getDeviceProfilesSource()  // Use custom or standard profiles // library marker kkossev.deviceProfileLibV4, line 235
    String source = (this.hasProperty('g_customProfilesV4') && g_customProfilesV4?.containsKey(dni)) ? "CUSTOM" : "STANDARD" // library marker kkossev.deviceProfileLibV4, line 236

    logDebug "populateCurrentProfile: using ${source} profiles source" // library marker kkossev.deviceProfileLibV4, line 238
    logDebug "populateCurrentProfile: profiles map has ${profiles?.size() ?: 0} entries: ${profiles?.keySet()}" // library marker kkossev.deviceProfileLibV4, line 239

    if (profiles == null || profiles.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 241
        logWarn "populateCurrentProfile: cannot populate profile for ${dni} - profiles source is null or empty" // library marker kkossev.deviceProfileLibV4, line 242
        return // library marker kkossev.deviceProfileLibV4, line 243
    } // library marker kkossev.deviceProfileLibV4, line 244

    Map sourceProfile = profiles[profileName] // library marker kkossev.deviceProfileLibV4, line 246
    logDebug "populateCurrentProfile: looking for profile '${profileName}' in ${source} profiles" // library marker kkossev.deviceProfileLibV4, line 247
    logDebug "populateCurrentProfile: sourceProfile is ${sourceProfile == null ? 'NULL' : 'FOUND with ' + sourceProfile.keySet().size() + ' keys'}" // library marker kkossev.deviceProfileLibV4, line 248

    if (sourceProfile) { // library marker kkossev.deviceProfileLibV4, line 250
        // Clone the profile data and remove fingerprints (already in g_deviceFingerprintsV4) // library marker kkossev.deviceProfileLibV4, line 251
        Map profileData = sourceProfile.clone() // library marker kkossev.deviceProfileLibV4, line 252
        logDebug "populateCurrentProfile: cloned profile has ${profileData?.keySet()?.size() ?: 0} keys: ${profileData?.keySet()}" // library marker kkossev.deviceProfileLibV4, line 253
        profileData?.remove('fingerprints') // library marker kkossev.deviceProfileLibV4, line 254
        if (g_currentProfilesV4 == null) { g_currentProfilesV4 = [:] }   // initialize if null // library marker kkossev.deviceProfileLibV4, line 255
        g_currentProfilesV4[dni] = profileData // library marker kkossev.deviceProfileLibV4, line 256
        logDebug "populateCurrentProfile: stored profile in g_currentProfilesV4[${dni}]" // library marker kkossev.deviceProfileLibV4, line 257

        sendInfoEvent "Successfully loaded profile '${profileName}' from ${source} profiles for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 259

        // Clear any stale WARNING attribute since we successfully loaded the profile // library marker kkossev.deviceProfileLibV4, line 261
        device.deleteCurrentState('WARNING') // library marker kkossev.deviceProfileLibV4, line 262
    } else { // library marker kkossev.deviceProfileLibV4, line 263
        logWarn "populateCurrentProfile: profile '${profileName}' not found in ${source} profiles for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 264
        logWarn "populateCurrentProfile: available profiles: ${profiles?.keySet()}" // library marker kkossev.deviceProfileLibV4, line 265
    } // library marker kkossev.deviceProfileLibV4, line 266
} // library marker kkossev.deviceProfileLibV4, line 267

/** // library marker kkossev.deviceProfileLibV4, line 269
 * Disposes of V3 profile data to free memory once all devices have their profiles loaded // library marker kkossev.deviceProfileLibV4, line 270
 * Should only be called when it's safe to remove V3 data // library marker kkossev.deviceProfileLibV4, line 271
 */ // library marker kkossev.deviceProfileLibV4, line 272
void disposeV3ProfilesIfReady() { // library marker kkossev.deviceProfileLibV4, line 273
    if (!this.hasProperty('g_currentProfilesV4') || !this.hasProperty('g_deviceProfilesV4')) {  // library marker kkossev.deviceProfileLibV4, line 274
        return // library marker kkossev.deviceProfileLibV4, line 275
    } // library marker kkossev.deviceProfileLibV4, line 276

    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 278
    if (g_currentProfilesV4?.containsKey(dni)) { // library marker kkossev.deviceProfileLibV4, line 279
        // This device has its profile loaded, it's safe to dispose V3 for this device // library marker kkossev.deviceProfileLibV4, line 280
        logDebug "disposeV3ProfilesIfReady: device ${dni} has current profile loaded - V3 can be disposed" // library marker kkossev.deviceProfileLibV4, line 281
        // Note: In a production environment, you might want more sophisticated logic // library marker kkossev.deviceProfileLibV4, line 282
        // to check if ALL active devices have their profiles loaded before disposing V3 // library marker kkossev.deviceProfileLibV4, line 283
    } else { // library marker kkossev.deviceProfileLibV4, line 284
        logDebug "disposeV3ProfilesIfReady: device ${dni} does not have current profile loaded - keeping V3" // library marker kkossev.deviceProfileLibV4, line 285
    } // library marker kkossev.deviceProfileLibV4, line 286
} // library marker kkossev.deviceProfileLibV4, line 287

/** // library marker kkossev.deviceProfileLibV4, line 289
 * Forces disposal of V4 profiles to free memory // library marker kkossev.deviceProfileLibV4, line 290
 * Use with caution - only when you're sure all needed profiles are in g_currentProfilesV4 // library marker kkossev.deviceProfileLibV4, line 291
 */ // library marker kkossev.deviceProfileLibV4, line 292
void forceDisposeV4Profiles() { // library marker kkossev.deviceProfileLibV4, line 293
    if (!this.hasProperty('g_deviceProfilesV4')) {  // library marker kkossev.deviceProfileLibV4, line 294
        return // library marker kkossev.deviceProfileLibV4, line 295
    } // library marker kkossev.deviceProfileLibV4, line 296

    int sizeBefore = g_deviceProfilesV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 298
    g_deviceProfilesV4 = null // library marker kkossev.deviceProfileLibV4, line 299
    if (this.hasProperty('g_profilesLoaded')) { g_profilesLoaded = false } // library marker kkossev.deviceProfileLibV4, line 300
    logInfo "forceDisposeV4Profiles: disposed ${sizeBefore} V4 profiles to free memory" // library marker kkossev.deviceProfileLibV4, line 301
} // library marker kkossev.deviceProfileLibV4, line 302

public Set     getDeviceProfiles()      { g_deviceProfilesV4 != null ? g_deviceProfilesV4?.keySet() : [] } // library marker kkossev.deviceProfileLibV4, line 304

// TODO - check why it returns list instead of set or map ??? TODO // library marker kkossev.deviceProfileLibV4, line 306
public List<String> getDeviceProfilesMap()   { // library marker kkossev.deviceProfileLibV4, line 307
    // if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 308
    // better don't ... // library marker kkossev.deviceProfileLibV4, line 309
    Map profiles = getDeviceProfilesSource()  // Use custom or standard profiles // library marker kkossev.deviceProfileLibV4, line 310
    if (profiles == null || profiles.isEmpty()) { return [] } // library marker kkossev.deviceProfileLibV4, line 311
    List<String> activeProfiles = [] // library marker kkossev.deviceProfileLibV4, line 312
    profiles.each { profileName, profileMap -> // library marker kkossev.deviceProfileLibV4, line 313
        if ((profileMap.device?.isDepricated ?: false) != true) { // library marker kkossev.deviceProfileLibV4, line 314
            activeProfiles.add(profileMap.description ?: '---') // library marker kkossev.deviceProfileLibV4, line 315
        } // library marker kkossev.deviceProfileLibV4, line 316
    } // library marker kkossev.deviceProfileLibV4, line 317
    return activeProfiles // library marker kkossev.deviceProfileLibV4, line 318
} // library marker kkossev.deviceProfileLibV4, line 319

// ---------------------------------- g_deviceProfilesV4 helper functions -------------------------------------------- // library marker kkossev.deviceProfileLibV4, line 321

/** // library marker kkossev.deviceProfileLibV4, line 323
 * Returns the device fingerprints map // library marker kkossev.deviceProfileLibV4, line 324
 * @return The g_deviceFingerprintsV4 map containing description and fingerprints for each profile // library marker kkossev.deviceProfileLibV4, line 325
 */ // library marker kkossev.deviceProfileLibV4, line 326
public Map getDeviceFingerprintsV4() { // library marker kkossev.deviceProfileLibV4, line 327
    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 328
    return this.hasProperty('g_deviceFingerprintsV4') ? g_deviceFingerprintsV4 : [:] // library marker kkossev.deviceProfileLibV4, line 329
} // library marker kkossev.deviceProfileLibV4, line 330

/** // library marker kkossev.deviceProfileLibV4, line 332
 * Returns the profile key for a given profile description. // library marker kkossev.deviceProfileLibV4, line 333
 * @param valueStr The profile description to search for. // library marker kkossev.deviceProfileLibV4, line 334
 * @return The profile key if found, otherwise null. // library marker kkossev.deviceProfileLibV4, line 335
 */ // library marker kkossev.deviceProfileLibV4, line 336
public String getProfileKey(final String valueStr) { // library marker kkossev.deviceProfileLibV4, line 337
    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 338
    Map profiles = getDeviceProfilesSource()  // Use custom or standard profiles // library marker kkossev.deviceProfileLibV4, line 339
    if (profiles != null) { return profiles.find { _, profileMap -> profileMap.description == valueStr }?.key } // library marker kkossev.deviceProfileLibV4, line 340
    else { return null } // library marker kkossev.deviceProfileLibV4, line 341
} // library marker kkossev.deviceProfileLibV4, line 342

/** // library marker kkossev.deviceProfileLibV4, line 344
 * Finds the preferences map for the given parameter. // library marker kkossev.deviceProfileLibV4, line 345
 * @param param The parameter to find the preferences map for. // library marker kkossev.deviceProfileLibV4, line 346
 * @param debug Whether or not to output debug logs. // library marker kkossev.deviceProfileLibV4, line 347
 * @return returns either tuyaDPs or attributes map, depending on where the preference (param) is found // library marker kkossev.deviceProfileLibV4, line 348
 * @return empty map [:] if param is not defined for this device. // library marker kkossev.deviceProfileLibV4, line 349
 */ // library marker kkossev.deviceProfileLibV4, line 350
private Map getPreferencesMapByName(final String param, boolean debug=false) { // library marker kkossev.deviceProfileLibV4, line 351
    Map foundMap = [:] // library marker kkossev.deviceProfileLibV4, line 352
    if (!(param in DEVICE?.preferences)) { if (debug) { log.warn "getPreferencesMapByName: preference ${param} not defined for this device!" } ; return [:] } // library marker kkossev.deviceProfileLibV4, line 353
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 354
    def preference // library marker kkossev.deviceProfileLibV4, line 355
    try { // library marker kkossev.deviceProfileLibV4, line 356
        preference = DEVICE?.preferences["$param"] // library marker kkossev.deviceProfileLibV4, line 357
        if (debug) { log.debug "getPreferencesMapByName: preference ${param} found. value is ${preference}" } // library marker kkossev.deviceProfileLibV4, line 358
        if (preference in [true, false]) { // library marker kkossev.deviceProfileLibV4, line 359
            // find the preference in the tuyaDPs map // library marker kkossev.deviceProfileLibV4, line 360
            logDebug "getPreferencesMapByName: preference ${param} is boolean" // library marker kkossev.deviceProfileLibV4, line 361
            return [:]     // no maps for predefined preferences ! // library marker kkossev.deviceProfileLibV4, line 362
        } // library marker kkossev.deviceProfileLibV4, line 363
        if (safeToInt(preference, -1) > 0) {             //if (preference instanceof Number) { // library marker kkossev.deviceProfileLibV4, line 364
            int dp = safeToInt(preference) // library marker kkossev.deviceProfileLibV4, line 365
            //if (debug) log.trace "getPreferencesMapByName: param ${param} preference ${preference} is number (${dp})" // library marker kkossev.deviceProfileLibV4, line 366
            foundMap = DEVICE?.tuyaDPs.find { it.dp == dp } // library marker kkossev.deviceProfileLibV4, line 367
        } // library marker kkossev.deviceProfileLibV4, line 368
        else { // cluster:attribute // library marker kkossev.deviceProfileLibV4, line 369
            //if (debug) { log.trace "${DEVICE?.attributes}" } // library marker kkossev.deviceProfileLibV4, line 370
            foundMap = DEVICE?.attributes.find { it.at == preference } // library marker kkossev.deviceProfileLibV4, line 371
        } // library marker kkossev.deviceProfileLibV4, line 372
    // TODO - could be also 'true' or 'false' ... // library marker kkossev.deviceProfileLibV4, line 373
    } catch (e) { // library marker kkossev.deviceProfileLibV4, line 374
        if (debug) { log.warn "getPreferencesMapByName: exception ${e} caught when getting preference ${param} !" } // library marker kkossev.deviceProfileLibV4, line 375
        return [:] // library marker kkossev.deviceProfileLibV4, line 376
    } // library marker kkossev.deviceProfileLibV4, line 377
    if (debug) { log.debug "getPreferencesMapByName: foundMap = ${foundMap}" } // library marker kkossev.deviceProfileLibV4, line 378
    return foundMap // library marker kkossev.deviceProfileLibV4, line 379
} // library marker kkossev.deviceProfileLibV4, line 380

public Map getAttributesMap(String attribName, boolean debug=false) { // library marker kkossev.deviceProfileLibV4, line 382
    Map foundMap = [:] // library marker kkossev.deviceProfileLibV4, line 383
    List<Map> searchMapList = [] // library marker kkossev.deviceProfileLibV4, line 384
    if (debug) { logDebug "getAttributesMap: searching for attribute ${attribName} in tuyaDPs" } // library marker kkossev.deviceProfileLibV4, line 385
    if (DEVICE?.tuyaDPs != null && DEVICE?.tuyaDPs != [:]) { // library marker kkossev.deviceProfileLibV4, line 386
        searchMapList =  DEVICE?.tuyaDPs // library marker kkossev.deviceProfileLibV4, line 387
        foundMap = searchMapList.find { it.name == attribName } // library marker kkossev.deviceProfileLibV4, line 388
        if (foundMap != null) { // library marker kkossev.deviceProfileLibV4, line 389
            if (debug) { logDebug "getAttributesMap: foundMap = ${foundMap}" } // library marker kkossev.deviceProfileLibV4, line 390
            return foundMap // library marker kkossev.deviceProfileLibV4, line 391
        } // library marker kkossev.deviceProfileLibV4, line 392
    } // library marker kkossev.deviceProfileLibV4, line 393
    if (debug) { logDebug "getAttributesMap: searching for attribute ${attribName} in attributes" } // library marker kkossev.deviceProfileLibV4, line 394
    if (DEVICE?.attributes != null && DEVICE?.attributes != [:]) { // library marker kkossev.deviceProfileLibV4, line 395
        searchMapList  =  DEVICE?.attributes // library marker kkossev.deviceProfileLibV4, line 396
        foundMap = searchMapList.find { it.name == attribName } // library marker kkossev.deviceProfileLibV4, line 397
        if (foundMap != null) { // library marker kkossev.deviceProfileLibV4, line 398
            if (debug) { logDebug "getAttributesMap: foundMap = ${foundMap}" } // library marker kkossev.deviceProfileLibV4, line 399
            return foundMap // library marker kkossev.deviceProfileLibV4, line 400
        } // library marker kkossev.deviceProfileLibV4, line 401
    } // library marker kkossev.deviceProfileLibV4, line 402
    if (debug) { logDebug "getAttributesMap: attribute ${attribName} not found in tuyaDPs or attributes map! foundMap=${foundMap}" } // library marker kkossev.deviceProfileLibV4, line 403
    return [:] // library marker kkossev.deviceProfileLibV4, line 404
} // library marker kkossev.deviceProfileLibV4, line 405

/** // library marker kkossev.deviceProfileLibV4, line 407
 * Resets the device preferences to their default values. // library marker kkossev.deviceProfileLibV4, line 408
 * @param debug A boolean indicating whether to output debug information. // library marker kkossev.deviceProfileLibV4, line 409
 */ // library marker kkossev.deviceProfileLibV4, line 410
public void resetPreferencesToDefaults(boolean debug=false) { // library marker kkossev.deviceProfileLibV4, line 411
    logDebug "resetPreferencesToDefaults: DEVICE=${DEVICE?.description} preferences=${DEVICE?.preferences}" // library marker kkossev.deviceProfileLibV4, line 412
    if (DEVICE == null || DEVICE?.preferences == null || DEVICE?.preferences == [:]) { logDebug 'Preferences not found!' ; return } // library marker kkossev.deviceProfileLibV4, line 413
    Map preferences = DEVICE?.preferences ?: [:] // library marker kkossev.deviceProfileLibV4, line 414
    if (preferences == null || preferences == [:]) { logDebug 'Preferences not found!' ; return } // library marker kkossev.deviceProfileLibV4, line 415
    Map parMap = [:] // library marker kkossev.deviceProfileLibV4, line 416
    preferences.each { parName, mapValue -> // library marker kkossev.deviceProfileLibV4, line 417
        //if (debug) { log.trace "$parName $mapValue" } // library marker kkossev.deviceProfileLibV4, line 418
        if ((mapValue in [true, false]) || (mapValue in ['true', 'false'])) { // library marker kkossev.deviceProfileLibV4, line 419
            logDebug "Preference ${parName} is predefined -> (${mapValue})"     // what was the idea here? // library marker kkossev.deviceProfileLibV4, line 420
            return // continue // library marker kkossev.deviceProfileLibV4, line 421
        } // library marker kkossev.deviceProfileLibV4, line 422
        parMap = getPreferencesMapByName(parName, false)    // the individual preference map // library marker kkossev.deviceProfileLibV4, line 423
        if (parMap == null || parMap?.isEmpty()) { logDebug "Preference ${parName} not found in tuyaDPs or attributes map!";  return }    // continue // library marker kkossev.deviceProfileLibV4, line 424
        // at:'0x0406:0x0020', name:'fadingTime', type:'enum', dt: '0x21', rw: 'rw', min:15, max:999, defVal:'30', scale:1, unit:'seconds', map:[15:'15 seconds', 30:'30 seconds', 60:'60 seconds', 120:'120 seconds', 300:'300 seconds'], title:'<b>Fading Time</b>',   description:'Radar fading time in seconds</i>'], // library marker kkossev.deviceProfileLibV4, line 425
        if (parMap?.defVal == null) { logDebug "no default value for preference ${parName} !" ; return }     // continue // library marker kkossev.deviceProfileLibV4, line 426
        if (debug) { log.info "setting par ${parMap.name} defVal = ${parMap.defVal} (type:${parMap.type})" } // library marker kkossev.deviceProfileLibV4, line 427
        String str = parMap.name // library marker kkossev.deviceProfileLibV4, line 428
        device.updateSetting("$str", [value:parMap.defVal as String, type:parMap.type]) // library marker kkossev.deviceProfileLibV4, line 429
    } // library marker kkossev.deviceProfileLibV4, line 430
    logInfo 'Preferences reset to default values' // library marker kkossev.deviceProfileLibV4, line 431
} // library marker kkossev.deviceProfileLibV4, line 432

/** // library marker kkossev.deviceProfileLibV4, line 434
 * Returns a list of valid parameters per model based on the device preferences. // library marker kkossev.deviceProfileLibV4, line 435
 * // library marker kkossev.deviceProfileLibV4, line 436
 * @return List of valid parameters. // library marker kkossev.deviceProfileLibV4, line 437
 */ // library marker kkossev.deviceProfileLibV4, line 438
private List<String> getValidParsPerModel() { // library marker kkossev.deviceProfileLibV4, line 439
    List<String> validPars = [] // library marker kkossev.deviceProfileLibV4, line 440
    if (DEVICE?.preferences != null && DEVICE?.preferences != [:]) { // library marker kkossev.deviceProfileLibV4, line 441
        // use the preferences to validate the parameters // library marker kkossev.deviceProfileLibV4, line 442
        validPars = DEVICE?.preferences.keySet().toList() // library marker kkossev.deviceProfileLibV4, line 443
    } // library marker kkossev.deviceProfileLibV4, line 444
    return validPars // library marker kkossev.deviceProfileLibV4, line 445
} // library marker kkossev.deviceProfileLibV4, line 446

/* groovylint-disable-next-line MethodReturnTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 448
private def getScaledPreferenceValue(String preference, Map dpMap) {        // TODO - not used ??? // library marker kkossev.deviceProfileLibV4, line 449
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 450
    def value = settings."${preference}" // library marker kkossev.deviceProfileLibV4, line 451
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 452
    def scaledValue // library marker kkossev.deviceProfileLibV4, line 453
    if (value == null) { // library marker kkossev.deviceProfileLibV4, line 454
        logDebug "getScaledPreferenceValue: preference ${preference} not found!" // library marker kkossev.deviceProfileLibV4, line 455
        return null // library marker kkossev.deviceProfileLibV4, line 456
    } // library marker kkossev.deviceProfileLibV4, line 457
    switch (dpMap.type) { // library marker kkossev.deviceProfileLibV4, line 458
        case 'number' : // library marker kkossev.deviceProfileLibV4, line 459
            scaledValue = safeToInt(value) // library marker kkossev.deviceProfileLibV4, line 460
            break // library marker kkossev.deviceProfileLibV4, line 461
        case 'decimal' : // library marker kkossev.deviceProfileLibV4, line 462
            scaledValue = safeToDouble(value) // library marker kkossev.deviceProfileLibV4, line 463
            if (dpMap.scale != null && dpMap.scale != 1) { // library marker kkossev.deviceProfileLibV4, line 464
                scaledValue = Math.round(scaledValue * dpMap.scale) // library marker kkossev.deviceProfileLibV4, line 465
            } // library marker kkossev.deviceProfileLibV4, line 466
            break // library marker kkossev.deviceProfileLibV4, line 467
        case 'bool' : // library marker kkossev.deviceProfileLibV4, line 468
            scaledValue = value == 'true' ? 1 : 0 // library marker kkossev.deviceProfileLibV4, line 469
            break // library marker kkossev.deviceProfileLibV4, line 470
        case 'enum' : // library marker kkossev.deviceProfileLibV4, line 471
            //logWarn "getScaledPreferenceValue: <b>ENUM</b> preference ${preference} type:${dpMap.type} value = ${value} dpMap.scale=${dpMap.scale}" // library marker kkossev.deviceProfileLibV4, line 472
            if (dpMap.map == null) { // library marker kkossev.deviceProfileLibV4, line 473
                logDebug "getScaledPreferenceValue: preference ${preference} has no map defined!" // library marker kkossev.deviceProfileLibV4, line 474
                return null // library marker kkossev.deviceProfileLibV4, line 475
            } // library marker kkossev.deviceProfileLibV4, line 476
            scaledValue = value // library marker kkossev.deviceProfileLibV4, line 477
            if (dpMap.scale != null && safeToInt(dpMap.scale) != 1) { // library marker kkossev.deviceProfileLibV4, line 478
                scaledValue = Math.round(safeToDouble(scaledValue ) * safeToInt(dpMap.scale)) // library marker kkossev.deviceProfileLibV4, line 479
            } // library marker kkossev.deviceProfileLibV4, line 480
            break // library marker kkossev.deviceProfileLibV4, line 481
        default : // library marker kkossev.deviceProfileLibV4, line 482
            logDebug "getScaledPreferenceValue: preference ${preference} has unsupported type ${dpMap.type}!" // library marker kkossev.deviceProfileLibV4, line 483
            return null // library marker kkossev.deviceProfileLibV4, line 484
    } // library marker kkossev.deviceProfileLibV4, line 485
    //logDebug "getScaledPreferenceValue: preference ${preference} value = ${value} scaledValue = ${scaledValue} (scale=${dpMap.scale})" // library marker kkossev.deviceProfileLibV4, line 486
    return scaledValue // library marker kkossev.deviceProfileLibV4, line 487
} // library marker kkossev.deviceProfileLibV4, line 488

// called from customUpdated() method in the custom driver // library marker kkossev.deviceProfileLibV4, line 490
// TODO !!!!!!!!!! - refactor it !!!  IAS settings do not use Tuya DPs !!! // library marker kkossev.deviceProfileLibV4, line 491
public void updateAllPreferences() { // library marker kkossev.deviceProfileLibV4, line 492
    logDebug "updateAllPreferences: preferences=${DEVICE?.preferences}" // library marker kkossev.deviceProfileLibV4, line 493
    if (DEVICE?.preferences == null || DEVICE?.preferences == [:]) { // library marker kkossev.deviceProfileLibV4, line 494
        logDebug "updateAllPreferences: no preferences defined for device profile ${getDeviceProfile()}" // library marker kkossev.deviceProfileLibV4, line 495
        return // library marker kkossev.deviceProfileLibV4, line 496
    } // library marker kkossev.deviceProfileLibV4, line 497
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 498
    def preferenceValue    // int or String for enums // library marker kkossev.deviceProfileLibV4, line 499
    // itterate over the preferences map and update the device settings // library marker kkossev.deviceProfileLibV4, line 500
    (DEVICE?.preferences).each { name, dp -> // library marker kkossev.deviceProfileLibV4, line 501
        Map foundMap = getPreferencesMapByName(name, false) // library marker kkossev.deviceProfileLibV4, line 502
        logDebug "updateAllPreferences: foundMap = ${foundMap}" // library marker kkossev.deviceProfileLibV4, line 503
        if (foundMap != null && foundMap != [:]) { // library marker kkossev.deviceProfileLibV4, line 504
            // preferenceValue = getScaledPreferenceValue(name, foundMap) // library marker kkossev.deviceProfileLibV4, line 505
            preferenceValue = settings."${name}" // library marker kkossev.deviceProfileLibV4, line 506
            logTrace"preferenceValue = ${preferenceValue}" // library marker kkossev.deviceProfileLibV4, line 507
            if (foundMap.type == 'enum' && foundMap.scale != null && foundMap.scale != 1 && foundMap.scale != 0) { // library marker kkossev.deviceProfileLibV4, line 508
                // scale the value // library marker kkossev.deviceProfileLibV4, line 509
                preferenceValue = (safeToDouble(preferenceValue) / safeToInt(foundMap.scale)) as double // library marker kkossev.deviceProfileLibV4, line 510
            } // library marker kkossev.deviceProfileLibV4, line 511
            if (preferenceValue != null) { // library marker kkossev.deviceProfileLibV4, line 512
                setPar(name, preferenceValue.toString()) // library marker kkossev.deviceProfileLibV4, line 513
            } // library marker kkossev.deviceProfileLibV4, line 514
            else { logDebug "updateAllPreferences: preference ${name} is not set (preferenceValue was null)" ;  return } // library marker kkossev.deviceProfileLibV4, line 515
        } // library marker kkossev.deviceProfileLibV4, line 516
        else { logDebug "warning: couldn't find map for preference ${name}" ; return }  // TODO - supress the warning if the preference was boolean true/false // library marker kkossev.deviceProfileLibV4, line 517
    } // library marker kkossev.deviceProfileLibV4, line 518
    return // library marker kkossev.deviceProfileLibV4, line 519
} // library marker kkossev.deviceProfileLibV4, line 520

/* groovylint-disable-next-line MethodReturnTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 522
def divideBy100(int val) { return (val as int) / 100 } // library marker kkossev.deviceProfileLibV4, line 523
int multiplyBy100(int val) { return (val as int) * 100 } // library marker kkossev.deviceProfileLibV4, line 524
int divideBy10(int val) { // library marker kkossev.deviceProfileLibV4, line 525
    if (val > 10) { return (val as int) / 10 } // library marker kkossev.deviceProfileLibV4, line 526
    else { return (val as int) } // library marker kkossev.deviceProfileLibV4, line 527
} // library marker kkossev.deviceProfileLibV4, line 528
int multiplyBy10(int val) { return (val as int) * 10 } // library marker kkossev.deviceProfileLibV4, line 529
int divideBy1(int val) { return (val as int) / 1 }    //tests // library marker kkossev.deviceProfileLibV4, line 530
int signedInt(int val) { // library marker kkossev.deviceProfileLibV4, line 531
    if (val > 127) { return (val as int) - 256 } // library marker kkossev.deviceProfileLibV4, line 532
    else { return (val as int) } // library marker kkossev.deviceProfileLibV4, line 533
} // library marker kkossev.deviceProfileLibV4, line 534
int invert(int val) { // library marker kkossev.deviceProfileLibV4, line 535
    if (settings.invertMotion == true) { return val == 0 ? 1 : 0 } // library marker kkossev.deviceProfileLibV4, line 536
    else { return val } // library marker kkossev.deviceProfileLibV4, line 537
} // library marker kkossev.deviceProfileLibV4, line 538

// called from setPar and sendAttribite methods for non-Tuya DPs // library marker kkossev.deviceProfileLibV4, line 540
private List<String> zclWriteAttribute(Map attributesMap, int scaledValue) { // library marker kkossev.deviceProfileLibV4, line 541
    if (attributesMap == null || attributesMap == [:]) { logWarn "attributesMap=${attributesMap}" ; return [] } // library marker kkossev.deviceProfileLibV4, line 542
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 543
    Map map = [:] // library marker kkossev.deviceProfileLibV4, line 544
    // cluster:attribute // library marker kkossev.deviceProfileLibV4, line 545
    try { // library marker kkossev.deviceProfileLibV4, line 546
        map['cluster'] = hubitat.helper.HexUtils.hexStringToInt((attributesMap.at).split(':')[0]) as Integer // library marker kkossev.deviceProfileLibV4, line 547
        map['attribute'] = hubitat.helper.HexUtils.hexStringToInt((attributesMap.at).split(':')[1]) as Integer // library marker kkossev.deviceProfileLibV4, line 548
        map['dt']  = (attributesMap.dt != null && attributesMap.dt != '') ? hubitat.helper.HexUtils.hexStringToInt(attributesMap.dt) as Integer : null // library marker kkossev.deviceProfileLibV4, line 549
        map['mfgCode'] = attributesMap.mfgCode ? attributesMap.mfgCode as String : null // library marker kkossev.deviceProfileLibV4, line 550
        map['ep'] = (attributesMap.ep != null && attributesMap.ep != '') ? hubitat.helper.HexUtils.hexStringToInt(attributesMap.ep) as Integer : null // library marker kkossev.deviceProfileLibV4, line 551
    } // library marker kkossev.deviceProfileLibV4, line 552
    catch (e) { logWarn "setPar: Exception caught while splitting cluser and attribute <b>$customSetFunction</b>(<b>$scaledValue</b>) (val=${val})) :  '${e}' " ; return [] } // library marker kkossev.deviceProfileLibV4, line 553
    // dt (data type) is obligatory when writing to a cluster... // library marker kkossev.deviceProfileLibV4, line 554
    if (attributesMap.rw != null && attributesMap.rw == 'rw' && map.dt == null) { // library marker kkossev.deviceProfileLibV4, line 555
        map.dt = attributesMap.type in ['number', 'decimal'] ? DataType.INT16 : DataType.ENUM8 // library marker kkossev.deviceProfileLibV4, line 556
        logDebug "cluster:attribute ${attributesMap.at} is read-write, but no data type (dt) is defined! Assuming 0x${zigbee.convertToHexString(map.dt, 2)}" // library marker kkossev.deviceProfileLibV4, line 557
    } // library marker kkossev.deviceProfileLibV4, line 558
    int tuyaDelay = DEVICE?.device?.tuyaDelay as Integer ?: 150     // library marker kkossev.deviceProfileLibV4, line 559
    if ((map.mfgCode != null && map.mfgCode != '') || (map.ep != null && map.ep != '')) { // library marker kkossev.deviceProfileLibV4, line 560
        Map mfgCode = map.mfgCode != null ? ['mfgCode':map.mfgCode] : [:] // library marker kkossev.deviceProfileLibV4, line 561
        Map ep = map.ep != null ? ['destEndpoint':map.ep] : [:] // library marker kkossev.deviceProfileLibV4, line 562
        Map mapOptions = [:] // library marker kkossev.deviceProfileLibV4, line 563
        if (mfgCode) mapOptions.putAll(mfgCode) // library marker kkossev.deviceProfileLibV4, line 564
        if (ep) mapOptions.putAll(ep) // library marker kkossev.deviceProfileLibV4, line 565
        //log.trace "$mapOptions" // library marker kkossev.deviceProfileLibV4, line 566
        // Get delay from device profile or use default // library marker kkossev.deviceProfileLibV4, line 567
        cmds = zigbee.writeAttribute(map.cluster as int, map.attribute as int, map.dt as int, scaledValue, mapOptions, delay = tuyaDelay) // library marker kkossev.deviceProfileLibV4, line 568
    } // library marker kkossev.deviceProfileLibV4, line 569
    else { // library marker kkossev.deviceProfileLibV4, line 570
        cmds = zigbee.writeAttribute(map.cluster as int, map.attribute as int, map.dt as int, scaledValue, [:], delay = tuyaDelay) // library marker kkossev.deviceProfileLibV4, line 571
    } // library marker kkossev.deviceProfileLibV4, line 572
    return cmds // library marker kkossev.deviceProfileLibV4, line 573
} // library marker kkossev.deviceProfileLibV4, line 574

/** // library marker kkossev.deviceProfileLibV4, line 576
 * Called from setPar() method only! // library marker kkossev.deviceProfileLibV4, line 577
 * Validates the parameter value based on the given dpMap type and scales it if needed. // library marker kkossev.deviceProfileLibV4, line 578
 * // library marker kkossev.deviceProfileLibV4, line 579
 * @param dpMap The map containing the parameter type, minimum and maximum values. // library marker kkossev.deviceProfileLibV4, line 580
 * @param val The value to be validated and scaled. // library marker kkossev.deviceProfileLibV4, line 581
 * @return The validated and scaled value if it is within the specified range, null otherwise. // library marker kkossev.deviceProfileLibV4, line 582
 */ // library marker kkossev.deviceProfileLibV4, line 583
/* groovylint-disable-next-line MethodReturnTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 584
private def validateAndScaleParameterValue(Map dpMap, String val) { // library marker kkossev.deviceProfileLibV4, line 585
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 586
    def value              // validated value - integer, floar // library marker kkossev.deviceProfileLibV4, line 587
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 588
    def scaledValue        // // library marker kkossev.deviceProfileLibV4, line 589
    //logDebug "validateAndScaleParameterValue: dpMap=${dpMap} val=${val}" // library marker kkossev.deviceProfileLibV4, line 590
    switch (dpMap.type) { // library marker kkossev.deviceProfileLibV4, line 591
        case 'number' : // library marker kkossev.deviceProfileLibV4, line 592
            // TODO - negative values ! // library marker kkossev.deviceProfileLibV4, line 593
            // TODO - better conversion to integer! // library marker kkossev.deviceProfileLibV4, line 594
            value = safeToInt(val, 0) // library marker kkossev.deviceProfileLibV4, line 595
            //scaledValue = value // library marker kkossev.deviceProfileLibV4, line 596
            // scale the value - added 10/26/2023 also for integer values ! // library marker kkossev.deviceProfileLibV4, line 597
            if (dpMap.scale != null) { // library marker kkossev.deviceProfileLibV4, line 598
                scaledValue = (value * dpMap.scale) as Integer // library marker kkossev.deviceProfileLibV4, line 599
            } // library marker kkossev.deviceProfileLibV4, line 600
            else { // library marker kkossev.deviceProfileLibV4, line 601
                scaledValue = value // library marker kkossev.deviceProfileLibV4, line 602
            } // library marker kkossev.deviceProfileLibV4, line 603
            break // library marker kkossev.deviceProfileLibV4, line 604

        case 'decimal' : // library marker kkossev.deviceProfileLibV4, line 606
            value = safeToDouble(val, 0.0) // library marker kkossev.deviceProfileLibV4, line 607
            // scale the value // library marker kkossev.deviceProfileLibV4, line 608
            if (dpMap.scale != null) { // library marker kkossev.deviceProfileLibV4, line 609
                scaledValue = (value * dpMap.scale) as Integer // library marker kkossev.deviceProfileLibV4, line 610
            } // library marker kkossev.deviceProfileLibV4, line 611
            else { // library marker kkossev.deviceProfileLibV4, line 612
                scaledValue = value // library marker kkossev.deviceProfileLibV4, line 613
            } // library marker kkossev.deviceProfileLibV4, line 614
            break // library marker kkossev.deviceProfileLibV4, line 615

        case 'bool' : // library marker kkossev.deviceProfileLibV4, line 617
            if (val == '0' || val == 'false')     { value = scaledValue = 0 } // library marker kkossev.deviceProfileLibV4, line 618
            else if (val == '1' || val == 'true') { value = scaledValue = 1 } // library marker kkossev.deviceProfileLibV4, line 619
            else { // library marker kkossev.deviceProfileLibV4, line 620
                logInfo "bool parameter <b>${val}</b>. value must be one of <b>0 1 false true</b>" // library marker kkossev.deviceProfileLibV4, line 621
                return null // library marker kkossev.deviceProfileLibV4, line 622
            } // library marker kkossev.deviceProfileLibV4, line 623
            break // library marker kkossev.deviceProfileLibV4, line 624
        case 'enum' : // library marker kkossev.deviceProfileLibV4, line 625
            // enums are always integer values // library marker kkossev.deviceProfileLibV4, line 626
            // check if the scaling is different than 1 in dpMap // library marker kkossev.deviceProfileLibV4, line 627
            logTrace "validateAndScaleParameterValue: enum parameter <b>${val}</b>. dpMap=${dpMap}" // library marker kkossev.deviceProfileLibV4, line 628
            Integer scale = safeToInt(dpMap.scale) // library marker kkossev.deviceProfileLibV4, line 629
            if (scale != null && scale != 0 && scale != 1) { // library marker kkossev.deviceProfileLibV4, line 630
                // we have a float parameter input - convert it to int // library marker kkossev.deviceProfileLibV4, line 631
                value = safeToDouble(val, -1.0) // library marker kkossev.deviceProfileLibV4, line 632
                scaledValue = (value * safeToInt(dpMap.scale)) as Integer // library marker kkossev.deviceProfileLibV4, line 633
            } // library marker kkossev.deviceProfileLibV4, line 634
            else { // library marker kkossev.deviceProfileLibV4, line 635
                value = scaledValue = safeToInt(val, -1) // library marker kkossev.deviceProfileLibV4, line 636
            } // library marker kkossev.deviceProfileLibV4, line 637
            if (scaledValue == null || scaledValue < 0) { // library marker kkossev.deviceProfileLibV4, line 638
                // get the keys of dpMap.map as a List // library marker kkossev.deviceProfileLibV4, line 639
                //List<String> keys = dpMap.map.keySet().toList() // library marker kkossev.deviceProfileLibV4, line 640
                //logDebug "${device.displayName} validateAndScaleParameterValue: enum parameter <b>${val}</b>. value must be one of <b>${keys}</b>" // library marker kkossev.deviceProfileLibV4, line 641
                // find the key for the value // library marker kkossev.deviceProfileLibV4, line 642
                String key = dpMap.map.find { it.value == val }?.key // library marker kkossev.deviceProfileLibV4, line 643
                logTrace "validateAndScaleParameterValue: enum parameter <b>${val}</b>. key=${key}" // library marker kkossev.deviceProfileLibV4, line 644
                if (key == null) { // library marker kkossev.deviceProfileLibV4, line 645
                    logInfo "invalid enum parameter <b>${val}</b>. value must be one of <b>${dpMap.map}</b>" // library marker kkossev.deviceProfileLibV4, line 646
                    return null // library marker kkossev.deviceProfileLibV4, line 647
                } // library marker kkossev.deviceProfileLibV4, line 648
                value = scaledValue = key as Integer // library marker kkossev.deviceProfileLibV4, line 649
            //return null // library marker kkossev.deviceProfileLibV4, line 650
            } // library marker kkossev.deviceProfileLibV4, line 651
            break // library marker kkossev.deviceProfileLibV4, line 652
        default : // library marker kkossev.deviceProfileLibV4, line 653
            logWarn "validateAndScaleParameterValue: unsupported dpMap type <b>${parType}</b>" // library marker kkossev.deviceProfileLibV4, line 654
            return null // library marker kkossev.deviceProfileLibV4, line 655
    } // library marker kkossev.deviceProfileLibV4, line 656
    //logTrace "validateAndScaleParameterValue before checking  scaledValue=${scaledValue}" // library marker kkossev.deviceProfileLibV4, line 657
    // check if the value is within the specified range // library marker kkossev.deviceProfileLibV4, line 658
    if ((dpMap.min != null && value < dpMap.min) || (dpMap.max != null && value > dpMap.max)) { // library marker kkossev.deviceProfileLibV4, line 659
        logWarn "${device.displayName} validateAndScaleParameterValue: invalid ${dpMap.name} parameter value <b>${value}</b> (scaled ${scaledValue}). Value must be within ${dpMap.min} and ${dpMap.max}" // library marker kkossev.deviceProfileLibV4, line 660
        return null // library marker kkossev.deviceProfileLibV4, line 661
    } // library marker kkossev.deviceProfileLibV4, line 662
    //logTrace "validateAndScaleParameterValue returning scaledValue=${scaledValue}" // library marker kkossev.deviceProfileLibV4, line 663
    return scaledValue // library marker kkossev.deviceProfileLibV4, line 664
} // library marker kkossev.deviceProfileLibV4, line 665

/** // library marker kkossev.deviceProfileLibV4, line 667
 * Sets the value of a parameter for a device. // library marker kkossev.deviceProfileLibV4, line 668
 * // library marker kkossev.deviceProfileLibV4, line 669
 * @param par The parameter name. // library marker kkossev.deviceProfileLibV4, line 670
 * @param val The parameter value. // library marker kkossev.deviceProfileLibV4, line 671
 * @return true if the parameter was successfully set, false otherwise. // library marker kkossev.deviceProfileLibV4, line 672
 */ // library marker kkossev.deviceProfileLibV4, line 673
public boolean setPar(final String parPar=null, final String val=null ) { // library marker kkossev.deviceProfileLibV4, line 674
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 675
    //Boolean validated = false // library marker kkossev.deviceProfileLibV4, line 676
    logDebug "setPar(${parPar}, ${val})" // library marker kkossev.deviceProfileLibV4, line 677
    if (DEVICE?.preferences == null || DEVICE?.preferences == [:]) { return false } // library marker kkossev.deviceProfileLibV4, line 678
    if (parPar == null /*|| !(par in getValidParsPerModel())*/) { logInfo "setPar: 'parameter' must be one of these : ${getValidParsPerModel()}"; return false } // library marker kkossev.deviceProfileLibV4, line 679
    String par = parPar.trim() // library marker kkossev.deviceProfileLibV4, line 680
    Map dpMap = getPreferencesMapByName(par, false)                                   // get the map for the parameter // library marker kkossev.deviceProfileLibV4, line 681
    if ( dpMap == null || dpMap == [:]) { logInfo "setPar: tuyaDPs map not found for parameter <b>${par}</b>"; return false } // library marker kkossev.deviceProfileLibV4, line 682
    if (val == null) { logInfo "setPar: 'value' must be specified for parameter <b>${par}</b> in the range ${dpMap.min} to ${dpMap.max}"; return false } // library marker kkossev.deviceProfileLibV4, line 683
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 684
    def scaledValue = validateAndScaleParameterValue(dpMap, val as String)      // convert the val to the correct type and scale it if needed // library marker kkossev.deviceProfileLibV4, line 685
    if (scaledValue == null) { // library marker kkossev.deviceProfileLibV4, line 686
        log.trace "$dpMap  ${dpMap.map}" // library marker kkossev.deviceProfileLibV4, line 687
        String helpTxt = "setPar: invalid parameter ${par} value <b>${val}</b>." // library marker kkossev.deviceProfileLibV4, line 688
        if (dpMap.min != null && dpMap.max != null) { helpTxt += " Must be in the range ${dpMap.min} to ${dpMap.max}" } // library marker kkossev.deviceProfileLibV4, line 689
        if (dpMap.map != null) { helpTxt += " Must be one of ${dpMap.map}" } // library marker kkossev.deviceProfileLibV4, line 690
        logInfo helpTxt // library marker kkossev.deviceProfileLibV4, line 691
        return false // library marker kkossev.deviceProfileLibV4, line 692
    } // library marker kkossev.deviceProfileLibV4, line 693

    // if there is a dedicated set function, use it // library marker kkossev.deviceProfileLibV4, line 695
    String capitalizedFirstChar = par[0].toUpperCase() + par[1..-1] // library marker kkossev.deviceProfileLibV4, line 696
    String customSetFunction = "customSet${capitalizedFirstChar}" // library marker kkossev.deviceProfileLibV4, line 697
    if (this.respondsTo(customSetFunction)) { // library marker kkossev.deviceProfileLibV4, line 698
        logDebug "setPar: found customSetFunction=${setFunction}, scaledValue=${scaledValue}  (val=${val})" // library marker kkossev.deviceProfileLibV4, line 699
        // execute the customSetFunction // library marker kkossev.deviceProfileLibV4, line 700
        try { cmds = "$customSetFunction"(scaledValue) } // library marker kkossev.deviceProfileLibV4, line 701
        catch (e) { logWarn "setPar: Exception caught while processing <b>$customSetFunction</b>(<b>$scaledValue</b>) (val=${val})) : '${e}'" ; return false } // library marker kkossev.deviceProfileLibV4, line 702
        logDebug "customSetFunction result is ${cmds}" // library marker kkossev.deviceProfileLibV4, line 703
        if (cmds != null && cmds != []) { // library marker kkossev.deviceProfileLibV4, line 704
            logInfo "setPar: (1) successfluly executed setPar <b>$customSetFunction</b>(<b>$scaledValue</b>)" // library marker kkossev.deviceProfileLibV4, line 705
            sendZigbeeCommands( cmds ) // library marker kkossev.deviceProfileLibV4, line 706
            return true // library marker kkossev.deviceProfileLibV4, line 707
        } // library marker kkossev.deviceProfileLibV4, line 708
        else { // library marker kkossev.deviceProfileLibV4, line 709
            logWarn "setPar: customSetFunction <b>$customSetFunction</b>(<b>$scaledValue</b>) returned null or empty list" // library marker kkossev.deviceProfileLibV4, line 710
        // continue with the default processing // library marker kkossev.deviceProfileLibV4, line 711
        } // library marker kkossev.deviceProfileLibV4, line 712
    } // library marker kkossev.deviceProfileLibV4, line 713
    if (isVirtual()) { // library marker kkossev.deviceProfileLibV4, line 714
        // set a virtual attribute // library marker kkossev.deviceProfileLibV4, line 715
        /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 716
        def valMiscType // library marker kkossev.deviceProfileLibV4, line 717
        logDebug "setPar: found virtual attribute ${par} value ${val}" // library marker kkossev.deviceProfileLibV4, line 718
        if (dpMap.type == 'enum') { // library marker kkossev.deviceProfileLibV4, line 719
            // find the key for the value // library marker kkossev.deviceProfileLibV4, line 720
            String key = dpMap.map.find { it.value == val }?.key // library marker kkossev.deviceProfileLibV4, line 721
            logTrace "setPar: enum parameter <b>${val}</b>. key=${key}" // library marker kkossev.deviceProfileLibV4, line 722
            if (key == null) { // library marker kkossev.deviceProfileLibV4, line 723
                logInfo "setPar: invalid virtual enum parameter <b>${val}</b>. value must be one of <b>${dpMap.map}</b>" // library marker kkossev.deviceProfileLibV4, line 724
                return false // library marker kkossev.deviceProfileLibV4, line 725
            } // library marker kkossev.deviceProfileLibV4, line 726
            valMiscType = dpMap.map[key as String] // library marker kkossev.deviceProfileLibV4, line 727
            logTrace "setPar: enum parameter <b>${val}</b>. key=${key} valMiscType=${valMiscType} dpMap.map=${dpMap.map}" // library marker kkossev.deviceProfileLibV4, line 728
            device.updateSetting("$par", [value:key as String, type:dpMap.type]) // library marker kkossev.deviceProfileLibV4, line 729
        } // library marker kkossev.deviceProfileLibV4, line 730
        else { // library marker kkossev.deviceProfileLibV4, line 731
            valMiscType = val // library marker kkossev.deviceProfileLibV4, line 732
            device.updateSetting("$par", [value:valMiscType, type:dpMap.type]) // library marker kkossev.deviceProfileLibV4, line 733
        } // library marker kkossev.deviceProfileLibV4, line 734
        String descriptionText = "${par} set to ${valMiscType}${dpMap.unit ?: ''} [virtual]" // library marker kkossev.deviceProfileLibV4, line 735
        sendEvent(name:par, value:valMiscType, unit:dpMap.unit ?: '', isDigital: true) // library marker kkossev.deviceProfileLibV4, line 736
        logInfo descriptionText // library marker kkossev.deviceProfileLibV4, line 737
        return true // library marker kkossev.deviceProfileLibV4, line 738
    } // library marker kkossev.deviceProfileLibV4, line 739

    // check whether this is a tuya DP or a cluster:attribute parameter // library marker kkossev.deviceProfileLibV4, line 741
    boolean isTuyaDP // library marker kkossev.deviceProfileLibV4, line 742

    /* groovylint-disable-next-line Instanceof */ // library marker kkossev.deviceProfileLibV4, line 744
    try { isTuyaDP = dpMap.dp instanceof Number } // library marker kkossev.deviceProfileLibV4, line 745
    catch (e) { logWarn"setPar: (1) exception ${e} caught while checking isNumber() preference ${preference}" ; isTuyaDP = false } // library marker kkossev.deviceProfileLibV4, line 746
    if (dpMap.dp != null && isTuyaDP) { // library marker kkossev.deviceProfileLibV4, line 747
        // Tuya DP // library marker kkossev.deviceProfileLibV4, line 748
        cmds = sendTuyaParameter(dpMap,  par, scaledValue) // library marker kkossev.deviceProfileLibV4, line 749
        if (cmds == null || cmds == []) { // library marker kkossev.deviceProfileLibV4, line 750
            logWarn "setPar: sendTuyaParameter par ${par} scaledValue ${scaledValue} returned null or empty list" // library marker kkossev.deviceProfileLibV4, line 751
            return false // library marker kkossev.deviceProfileLibV4, line 752
        } // library marker kkossev.deviceProfileLibV4, line 753
        else { // library marker kkossev.deviceProfileLibV4, line 754
            logInfo "setPar: (2) sending parameter <b>$par</b> (<b>$val</b> (scaledValue=${scaledValue}))" // library marker kkossev.deviceProfileLibV4, line 755
            sendZigbeeCommands(cmds) // library marker kkossev.deviceProfileLibV4, line 756
            return true // library marker kkossev.deviceProfileLibV4, line 757
        } // library marker kkossev.deviceProfileLibV4, line 758
    } // library marker kkossev.deviceProfileLibV4, line 759
    else if (dpMap.at != null) { // library marker kkossev.deviceProfileLibV4, line 760
        // cluster:attribute // library marker kkossev.deviceProfileLibV4, line 761
        logDebug "setPar: found at=${dpMap.at} dt=${dpMap.dt} mfgCode=${dpMap.mfgCode} scaledValue=${scaledValue}  (val=${val})" // library marker kkossev.deviceProfileLibV4, line 762
        int signedIntScaled = convertSignedInts(scaledValue, dpMap) // library marker kkossev.deviceProfileLibV4, line 763
        cmds = zclWriteAttribute(dpMap, signedIntScaled) // library marker kkossev.deviceProfileLibV4, line 764
        if (cmds == null || cmds == []) { // library marker kkossev.deviceProfileLibV4, line 765
            logWarn "setPar: failed to write cluster:attribute ${dpMap.at} value ${scaledValue}" // library marker kkossev.deviceProfileLibV4, line 766
            return false // library marker kkossev.deviceProfileLibV4, line 767
        } // library marker kkossev.deviceProfileLibV4, line 768
    } // library marker kkossev.deviceProfileLibV4, line 769
    else { logWarn "setPar: invalid dp or at value <b>${dpMap.dp}</b> for parameter <b>${par}</b>" ; return false } // library marker kkossev.deviceProfileLibV4, line 770
    logInfo "setPar: (3) successfluly executed setPar <b>$customSetFunction</b>(<b>$scaledValue</b>)" // library marker kkossev.deviceProfileLibV4, line 771
    sendZigbeeCommands( cmds ) // library marker kkossev.deviceProfileLibV4, line 772
    return true // library marker kkossev.deviceProfileLibV4, line 773
} // library marker kkossev.deviceProfileLibV4, line 774

// function to send a Tuya command to data point taken from dpMap with value tuyaValue and type taken from dpMap // library marker kkossev.deviceProfileLibV4, line 776
// TODO - reuse it !!! // library marker kkossev.deviceProfileLibV4, line 777
/* groovylint-disable-next-line MethodParameterTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 778
public List<String> sendTuyaParameter( Map dpMap, String par, tuyaValue) { // library marker kkossev.deviceProfileLibV4, line 779
    //logDebug "sendTuyaParameter: trying to send parameter ${par} value ${tuyaValue}" // library marker kkossev.deviceProfileLibV4, line 780
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 781
    if (dpMap == null) { logWarn "sendTuyaParameter: tuyaDPs map not found for parameter <b>${par}</b>" ; return [] } // library marker kkossev.deviceProfileLibV4, line 782
    String dp = zigbee.convertToHexString(dpMap.dp, 2) // library marker kkossev.deviceProfileLibV4, line 783
    if (dpMap.dp <= 0 || dpMap.dp >= 256) { // library marker kkossev.deviceProfileLibV4, line 784
        logWarn "sendTuyaParameter: invalid dp <b>${dpMap.dp}</b> for parameter <b>${par}</b>" // library marker kkossev.deviceProfileLibV4, line 785
        return [] // library marker kkossev.deviceProfileLibV4, line 786
    } // library marker kkossev.deviceProfileLibV4, line 787
    String dpType // library marker kkossev.deviceProfileLibV4, line 788
    if (dpMap.dt == null) { // library marker kkossev.deviceProfileLibV4, line 789
        dpType = dpMap.type == 'bool' ? DP_TYPE_BOOL : dpMap.type == 'enum' ? DP_TYPE_ENUM : (dpMap.type in ['value', 'number', 'decimal']) ? DP_TYPE_VALUE : null // library marker kkossev.deviceProfileLibV4, line 790
    } // library marker kkossev.deviceProfileLibV4, line 791
    else { // library marker kkossev.deviceProfileLibV4, line 792
        dpType = dpMap.dt // "01" - bool, "02" - enum, "03" - value // library marker kkossev.deviceProfileLibV4, line 793
    } // library marker kkossev.deviceProfileLibV4, line 794
    if (dpType == null) { // library marker kkossev.deviceProfileLibV4, line 795
        logWarn "sendTuyaParameter: invalid dpType <b>${dpMap.type}</b> for parameter <b>${par}</b>" // library marker kkossev.deviceProfileLibV4, line 796
        return [] // library marker kkossev.deviceProfileLibV4, line 797
    } // library marker kkossev.deviceProfileLibV4, line 798
    // sendTuyaCommand // library marker kkossev.deviceProfileLibV4, line 799
    String dpValHex = dpType == DP_TYPE_VALUE ? zigbee.convertToHexString(tuyaValue as int, 8) : zigbee.convertToHexString(tuyaValue as int, 2) // library marker kkossev.deviceProfileLibV4, line 800
    logDebug "sendTuyaParameter: sending parameter ${par} dpValHex ${dpValHex} (raw=${tuyaValue}) Tuya dp=${dp} dpType=${dpType} " // library marker kkossev.deviceProfileLibV4, line 801
    if (dpMap.tuyaCmd != null ) { // library marker kkossev.deviceProfileLibV4, line 802
        cmds = sendTuyaCommand( dp, dpType, dpValHex, dpMap.tuyaCmd as int) // library marker kkossev.deviceProfileLibV4, line 803
    } // library marker kkossev.deviceProfileLibV4, line 804
    else { // library marker kkossev.deviceProfileLibV4, line 805
        cmds = sendTuyaCommand( dp, dpType, dpValHex) // library marker kkossev.deviceProfileLibV4, line 806
    } // library marker kkossev.deviceProfileLibV4, line 807
    return cmds // library marker kkossev.deviceProfileLibV4, line 808
} // library marker kkossev.deviceProfileLibV4, line 809

private int convertSignedInts(int val, Map dpMap) { // library marker kkossev.deviceProfileLibV4, line 811
    if (dpMap.dt == '0x28') { // library marker kkossev.deviceProfileLibV4, line 812
        if (val > 127) { return (val as int) - 256 } // library marker kkossev.deviceProfileLibV4, line 813
        else { return (val as int) } // library marker kkossev.deviceProfileLibV4, line 814
    } // library marker kkossev.deviceProfileLibV4, line 815
    else if (dpMap.dt == '0x29') { // library marker kkossev.deviceProfileLibV4, line 816
        if (val > 32767) { return (val as int) - 65536 } // library marker kkossev.deviceProfileLibV4, line 817
        else { return (val as int) } // library marker kkossev.deviceProfileLibV4, line 818
    } // library marker kkossev.deviceProfileLibV4, line 819
    else { return (val as int) } // library marker kkossev.deviceProfileLibV4, line 820
} // library marker kkossev.deviceProfileLibV4, line 821

/* groovylint-disable-next-line MethodParameterTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 823
public boolean sendAttribute(String par=null, val=null ) { // library marker kkossev.deviceProfileLibV4, line 824
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 825
    //Boolean validated = false // library marker kkossev.deviceProfileLibV4, line 826
    logDebug "sendAttribute(${par}, ${val})" // library marker kkossev.deviceProfileLibV4, line 827
    if (par == null || DEVICE?.preferences == null || DEVICE?.preferences == [:]) { logDebug 'DEVICE.preferences is empty!' ; return false } // library marker kkossev.deviceProfileLibV4, line 828

    Map dpMap = getAttributesMap(par, false)                                   // get the map for the attribute // library marker kkossev.deviceProfileLibV4, line 830
    l//log.trace "sendAttribute: dpMap=${dpMap}" // library marker kkossev.deviceProfileLibV4, line 831
    if (dpMap == null || dpMap?.isEmpty()) { logWarn "sendAttribute: map not found for parameter <b>${par}</b>"; return false } // library marker kkossev.deviceProfileLibV4, line 832
    if (val == null) { logWarn "sendAttribute: 'value' must be specified for parameter <b>${par}</b> in the range ${dpMap.min} to ${dpMap.max}"; return false } // library marker kkossev.deviceProfileLibV4, line 833
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 834
    def scaledValue = validateAndScaleParameterValue(dpMap, val as String)      // convert the val to the correct type and scale it if needed // library marker kkossev.deviceProfileLibV4, line 835
    if (scaledValue == null) { logWarn "sendAttribute: invalid parameter value <b>${val}</b>. Must be in the range ${dpMap.min} to ${dpMap.max}"; return false } // library marker kkossev.deviceProfileLibV4, line 836
    logDebug "sendAttribute: parameter ${par} value ${val}, type ${dpMap.type} validated and scaled to ${scaledValue} type=${dpMap.type}" // library marker kkossev.deviceProfileLibV4, line 837
    // if there is a dedicated set function, use it // library marker kkossev.deviceProfileLibV4, line 838
    String capitalizedFirstChar = par[0].toUpperCase() + par[1..-1] // library marker kkossev.deviceProfileLibV4, line 839
    String customSetFunction = "customSet${capitalizedFirstChar}" // library marker kkossev.deviceProfileLibV4, line 840
    if (this.respondsTo(customSetFunction) /*&& !(customSetFunction in ["setHeatingSetpoint", "setCoolingSetpoint", "setThermostatMode"])*/) { // library marker kkossev.deviceProfileLibV4, line 841
        logDebug "sendAttribute: found customSetFunction=${customSetFunction}, scaledValue=${scaledValue}  (val=${val})" // library marker kkossev.deviceProfileLibV4, line 842
        // execute the customSetFunction // library marker kkossev.deviceProfileLibV4, line 843
        try { // library marker kkossev.deviceProfileLibV4, line 844
            cmds = "$customSetFunction"(scaledValue) // library marker kkossev.deviceProfileLibV4, line 845
        } // library marker kkossev.deviceProfileLibV4, line 846
        catch (e) { // library marker kkossev.deviceProfileLibV4, line 847
            logWarn "sendAttribute: Exception '${e}'caught while processing <b>$customSetFunction</b>(<b>$scaledValue</b>) (val=${val}))" // library marker kkossev.deviceProfileLibV4, line 848
            return false // library marker kkossev.deviceProfileLibV4, line 849
        } // library marker kkossev.deviceProfileLibV4, line 850
        logDebug "customSetFunction result is ${cmds}" // library marker kkossev.deviceProfileLibV4, line 851
        if (cmds != null && cmds != []) { // library marker kkossev.deviceProfileLibV4, line 852
            logDebug "sendAttribute: successfluly executed sendAttribute <b>$customSetFunction</b>(<b>$scaledValue</b>)" // library marker kkossev.deviceProfileLibV4, line 853
            sendZigbeeCommands( cmds ) // library marker kkossev.deviceProfileLibV4, line 854
            return true // library marker kkossev.deviceProfileLibV4, line 855
        } // library marker kkossev.deviceProfileLibV4, line 856
        else { // library marker kkossev.deviceProfileLibV4, line 857
            logDebug "sendAttribute: customSetFunction <b>$customSetFunction</b>(<b>$scaledValue</b>) returned null or empty list, continue with the default processing" // library marker kkossev.deviceProfileLibV4, line 858
        // continue with the default processing // library marker kkossev.deviceProfileLibV4, line 859
        } // library marker kkossev.deviceProfileLibV4, line 860
    } // library marker kkossev.deviceProfileLibV4, line 861
    else { // library marker kkossev.deviceProfileLibV4, line 862
        logDebug "sendAttribute: SKIPPED customSetFunction ${customSetFunction}, continue with the default processing" // library marker kkossev.deviceProfileLibV4, line 863
    } // library marker kkossev.deviceProfileLibV4, line 864
    // check whether this is a tuya DP or a cluster:attribute parameter or a virtual device // library marker kkossev.deviceProfileLibV4, line 865
    if (isVirtual()) { // library marker kkossev.deviceProfileLibV4, line 866
        // send a virtual attribute // library marker kkossev.deviceProfileLibV4, line 867
        logDebug "sendAttribute: found virtual attribute ${par} value ${val}" // library marker kkossev.deviceProfileLibV4, line 868
        // patch !! // library marker kkossev.deviceProfileLibV4, line 869
        if (par == 'heatingSetpoint') { // library marker kkossev.deviceProfileLibV4, line 870
            sendHeatingSetpointEvent(val) // library marker kkossev.deviceProfileLibV4, line 871
        } // library marker kkossev.deviceProfileLibV4, line 872
        else { // library marker kkossev.deviceProfileLibV4, line 873
            String descriptionText = "${par} is ${val} [virtual]" // library marker kkossev.deviceProfileLibV4, line 874
            sendEvent(name:par, value:val, isDigital: true) // library marker kkossev.deviceProfileLibV4, line 875
            logInfo descriptionText // library marker kkossev.deviceProfileLibV4, line 876
        } // library marker kkossev.deviceProfileLibV4, line 877
        return true // library marker kkossev.deviceProfileLibV4, line 878
    } // library marker kkossev.deviceProfileLibV4, line 879
    else { // library marker kkossev.deviceProfileLibV4, line 880
        logTrace "sendAttribute: not a virtual device (device.controllerType = ${device.controllerType}), continue " // library marker kkossev.deviceProfileLibV4, line 881
    } // library marker kkossev.deviceProfileLibV4, line 882
    boolean isTuyaDP // library marker kkossev.deviceProfileLibV4, line 883
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 884
    def preference = dpMap.dp   // TODO - remove it? // library marker kkossev.deviceProfileLibV4, line 885
    try { // library marker kkossev.deviceProfileLibV4, line 886
        isTuyaDP = dpMap.dp instanceof Number       // check if dpMap.dp is a number // library marker kkossev.deviceProfileLibV4, line 887
    } // library marker kkossev.deviceProfileLibV4, line 888
    catch (e) { // library marker kkossev.deviceProfileLibV4, line 889
        if (debug) { log.warn "sendAttribute: exception ${e} caught while checking isNumber() preference ${preference}" } // library marker kkossev.deviceProfileLibV4, line 890
        return false // library marker kkossev.deviceProfileLibV4, line 891
    } // library marker kkossev.deviceProfileLibV4, line 892
    if (dpMap.dp != null && isTuyaDP) { // library marker kkossev.deviceProfileLibV4, line 893
        // Tuya DP // library marker kkossev.deviceProfileLibV4, line 894
        cmds = sendTuyaParameter(dpMap,  par, scaledValue) // library marker kkossev.deviceProfileLibV4, line 895
        if (cmds == null || cmds == []) { // library marker kkossev.deviceProfileLibV4, line 896
            logWarn "sendAttribute: sendTuyaParameter par ${par} scaledValue ${scaledValue} returned null or empty list" // library marker kkossev.deviceProfileLibV4, line 897
            return false // library marker kkossev.deviceProfileLibV4, line 898
        } // library marker kkossev.deviceProfileLibV4, line 899
        else { // library marker kkossev.deviceProfileLibV4, line 900
            logDebug "sendAttribute: successfluly executed sendAttribute <b>$customSetFunction</b>(<b>$val</b> (scaledValue=${scaledValue}))" // library marker kkossev.deviceProfileLibV4, line 901
            sendZigbeeCommands( cmds ) // library marker kkossev.deviceProfileLibV4, line 902
            return true // library marker kkossev.deviceProfileLibV4, line 903
        } // library marker kkossev.deviceProfileLibV4, line 904
    } // library marker kkossev.deviceProfileLibV4, line 905
    /* groovylint-disable-next-line EmptyIfStatement */ // library marker kkossev.deviceProfileLibV4, line 906
    else if (dpMap.at != null && dpMap.at == 'virtual') { // library marker kkossev.deviceProfileLibV4, line 907
    // send a virtual attribute // library marker kkossev.deviceProfileLibV4, line 908
    } // library marker kkossev.deviceProfileLibV4, line 909
    else if (dpMap.at != null) { // library marker kkossev.deviceProfileLibV4, line 910
        // cluster:attribute // library marker kkossev.deviceProfileLibV4, line 911
        cmds = zclWriteAttribute(dpMap, scaledValue) // library marker kkossev.deviceProfileLibV4, line 912
        if (cmds == null || cmds == []) { // library marker kkossev.deviceProfileLibV4, line 913
            logWarn "sendAttribute: failed to write cluster:attribute ${dpMap.at} value ${scaledValue}" // library marker kkossev.deviceProfileLibV4, line 914
            return false // library marker kkossev.deviceProfileLibV4, line 915
        } // library marker kkossev.deviceProfileLibV4, line 916
    } // library marker kkossev.deviceProfileLibV4, line 917
    else { // library marker kkossev.deviceProfileLibV4, line 918
        logWarn "sendAttribute: invalid dp or at value <b>${dpMap.dp}</b> for parameter <b>${par}</b>" // library marker kkossev.deviceProfileLibV4, line 919
        return false // library marker kkossev.deviceProfileLibV4, line 920
    } // library marker kkossev.deviceProfileLibV4, line 921
    logDebug "sendAttribute: successfluly executed sendAttribute <b>$customSetFunction</b>(<b>$scaledValue</b>)" // library marker kkossev.deviceProfileLibV4, line 922
    sendZigbeeCommands( cmds ) // library marker kkossev.deviceProfileLibV4, line 923
    return true // library marker kkossev.deviceProfileLibV4, line 924
} // library marker kkossev.deviceProfileLibV4, line 925

@Field static Map debugCommandsMap = ['printFingerprintsV4':'', 'printPreferences':'', 'resetStats':'', 'updateAllPreferences': '', 'resetPreferencesToDefaults': '', 'initialize': '', 'validateAndFixPreferences': '', 'profilesV4info': '', 'clearProfilesCache': 'clearProfilesCacheInfo'] // library marker kkossev.deviceProfileLibV4, line 927

/** // library marker kkossev.deviceProfileLibV4, line 929
 * SENDS a list of Zigbee commands to be sent to the device. // library marker kkossev.deviceProfileLibV4, line 930
 * @param command - The command to send. Must be one of the commands defined in the DEVICE.commands map. // library marker kkossev.deviceProfileLibV4, line 931
 * @param val     - The value to send with the command, can be null. // library marker kkossev.deviceProfileLibV4, line 932
 * @return true on success, false otherwise. // library marker kkossev.deviceProfileLibV4, line 933
 */ // library marker kkossev.deviceProfileLibV4, line 934
public boolean sendCommand(final String command_orig=null, final String val_orig=null) { // library marker kkossev.deviceProfileLibV4, line 935
    //logDebug "sending command ${command}(${val}))" // library marker kkossev.deviceProfileLibV4, line 936
    final String command = command_orig?.trim() // library marker kkossev.deviceProfileLibV4, line 937
    final String val = val_orig?.trim() // library marker kkossev.deviceProfileLibV4, line 938
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 939

    // Hidden command to enable/disable debug commands dynamically // library marker kkossev.deviceProfileLibV4, line 941
    if (command == '_DEBUG') { // library marker kkossev.deviceProfileLibV4, line 942
        if (val in ['true', '1']) { _DEBUG = true; logInfo "Debug commands ENABLED via _DEBUG command"; return true } // library marker kkossev.deviceProfileLibV4, line 943
        else if (val in ['false', '0']) { _DEBUG = false; logInfo "Debug commands DISABLED via _DEBUG command"; return true } // library marker kkossev.deviceProfileLibV4, line 944
        else { logWarn "_DEBUG command requires value: true/false or 1/0"; return false } // library marker kkossev.deviceProfileLibV4, line 945
    } // library marker kkossev.deviceProfileLibV4, line 946
    Map supportedCommandsMap = DEVICE?.commands as Map ?: [:] // library marker kkossev.deviceProfileLibV4, line 947

    if (_DEBUG || settings.logEnable) { supportedCommandsMap += debugCommandsMap } // library marker kkossev.deviceProfileLibV4, line 949
    if (supportedCommandsMap?.isEmpty()) { logInfo "sendCommand: no commands defined for device profile ${getDeviceProfile()} !"; return false } // library marker kkossev.deviceProfileLibV4, line 950

    // Create supportedCommandsList based on the same condition // library marker kkossev.deviceProfileLibV4, line 952
    List supportedCommandsList // library marker kkossev.deviceProfileLibV4, line 953
    if (_DEBUG || settings.logEnable) { // library marker kkossev.deviceProfileLibV4, line 954
        supportedCommandsList = supportedCommandsMap.keySet() as List // library marker kkossev.deviceProfileLibV4, line 955
    } else { // library marker kkossev.deviceProfileLibV4, line 956
        supportedCommandsList = DEVICE?.commands?.keySet() as List ?: [] // library marker kkossev.deviceProfileLibV4, line 957
    } // library marker kkossev.deviceProfileLibV4, line 958

    // check if the command is defined in the supported commands // library marker kkossev.deviceProfileLibV4, line 960
    if (command == null || !(command in supportedCommandsList)) { // library marker kkossev.deviceProfileLibV4, line 961
        logInfo "sendCommand: the command <b>${(command ?: '')}</b> for device profile '${DEVICE?.description}' must be one of these : ${supportedCommandsList}" // library marker kkossev.deviceProfileLibV4, line 962
        return false // library marker kkossev.deviceProfileLibV4, line 963
    } // library marker kkossev.deviceProfileLibV4, line 964

    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 966
    def func, funcResult // library marker kkossev.deviceProfileLibV4, line 967
    try { // library marker kkossev.deviceProfileLibV4, line 968
        // Search in the merged supportedCommandsMap (includes debug commands when enabled) // library marker kkossev.deviceProfileLibV4, line 969
        func = supportedCommandsMap.find { it.key == command }.value // library marker kkossev.deviceProfileLibV4, line 970
        // added 01/25/2025 : the commands now can be shortened // library marker kkossev.deviceProfileLibV4, line 971
        if (func == null || func == '') { // library marker kkossev.deviceProfileLibV4, line 972
            func = command // library marker kkossev.deviceProfileLibV4, line 973
        } // library marker kkossev.deviceProfileLibV4, line 974
        if (val != null && val != '') { // library marker kkossev.deviceProfileLibV4, line 975
            logInfo "executed <b>$func</b>($val)" // library marker kkossev.deviceProfileLibV4, line 976
            funcResult = "${func}"(val) // library marker kkossev.deviceProfileLibV4, line 977
        } // library marker kkossev.deviceProfileLibV4, line 978
        else { // library marker kkossev.deviceProfileLibV4, line 979
            logInfo "executed <b>$func</b>()" // library marker kkossev.deviceProfileLibV4, line 980
            funcResult = "${func}"() // library marker kkossev.deviceProfileLibV4, line 981
        } // library marker kkossev.deviceProfileLibV4, line 982
    } // library marker kkossev.deviceProfileLibV4, line 983
    catch (e) { // library marker kkossev.deviceProfileLibV4, line 984
        logWarn "sendCommand: Exception '${e}' caught while processing <b>$func</b>(${val})" // library marker kkossev.deviceProfileLibV4, line 985
        return false // library marker kkossev.deviceProfileLibV4, line 986
    } // library marker kkossev.deviceProfileLibV4, line 987
    // funcResult is expected to be list of commands to be sent to the device, but can also return boolean or null // library marker kkossev.deviceProfileLibV4, line 988
    // check if the result is a list of commands // library marker kkossev.deviceProfileLibV4, line 989
    /* groovylint-disable-next-line Instanceof */ // library marker kkossev.deviceProfileLibV4, line 990
    if (funcResult instanceof List) { // library marker kkossev.deviceProfileLibV4, line 991
        cmds = funcResult // library marker kkossev.deviceProfileLibV4, line 992
        if (cmds != null && cmds != []) { // library marker kkossev.deviceProfileLibV4, line 993
            sendZigbeeCommands( cmds ) // library marker kkossev.deviceProfileLibV4, line 994
        } // library marker kkossev.deviceProfileLibV4, line 995
    } // library marker kkossev.deviceProfileLibV4, line 996
    else if (funcResult == null) { // library marker kkossev.deviceProfileLibV4, line 997
        return false // library marker kkossev.deviceProfileLibV4, line 998
    } // library marker kkossev.deviceProfileLibV4, line 999
     else { // library marker kkossev.deviceProfileLibV4, line 1000
        logDebug "sendCommand: <b>$func</b>(${val}) returned <b>${funcResult}</b> instead of a list of commands!" // library marker kkossev.deviceProfileLibV4, line 1001
        return false // library marker kkossev.deviceProfileLibV4, line 1002
    } // library marker kkossev.deviceProfileLibV4, line 1003
    return true // library marker kkossev.deviceProfileLibV4, line 1004
} // library marker kkossev.deviceProfileLibV4, line 1005

/** // library marker kkossev.deviceProfileLibV4, line 1007
 * This method takes a string parameter and a boolean debug flag as input and returns a map containing the input details. // library marker kkossev.deviceProfileLibV4, line 1008
 * The method checks if the input parameter is defined in the device preferences and returns null if it is not. // library marker kkossev.deviceProfileLibV4, line 1009
 * It then checks if the input parameter is a boolean value and skips it if it is. // library marker kkossev.deviceProfileLibV4, line 1010
 * The method also checks if the input parameter is a number and sets the isTuyaDP flag accordingly. // library marker kkossev.deviceProfileLibV4, line 1011
 * If the input parameter is read-only, the method returns null. // library marker kkossev.deviceProfileLibV4, line 1012
 * The method then populates the input map with the name, type, title, description, range, options, and default value of the input parameter. // library marker kkossev.deviceProfileLibV4, line 1013
 * If the input parameter type is not supported, the method returns null. // library marker kkossev.deviceProfileLibV4, line 1014
 * @param param The input parameter to be checked. // library marker kkossev.deviceProfileLibV4, line 1015
 * @param debug A boolean flag indicating whether to log debug messages or not. // library marker kkossev.deviceProfileLibV4, line 1016
 * @return A map containing the input details. // library marker kkossev.deviceProfileLibV4, line 1017
 */ // library marker kkossev.deviceProfileLibV4, line 1018
public Map inputIt(String paramPar, boolean debug = false) { // library marker kkossev.deviceProfileLibV4, line 1019
    String param = paramPar.trim() // library marker kkossev.deviceProfileLibV4, line 1020
    Map input = [:] // library marker kkossev.deviceProfileLibV4, line 1021
    Map foundMap = [:] // library marker kkossev.deviceProfileLibV4, line 1022
    if (!(param in DEVICE?.preferences)) { if (debug) { log.warn "inputIt: preference ${param} not defined for this device!" } ; return [:] } // library marker kkossev.deviceProfileLibV4, line 1023
    Object preference // library marker kkossev.deviceProfileLibV4, line 1024
    try { preference = DEVICE?.preferences["$param"] } // library marker kkossev.deviceProfileLibV4, line 1025
    catch (e) { if (debug) { log.warn "inputIt: exception ${e} caught while parsing preference ${param} value ${preference}" } ; return [:] } // library marker kkossev.deviceProfileLibV4, line 1026
    //  check for boolean values // library marker kkossev.deviceProfileLibV4, line 1027
    try { if (preference in [true, false]) { if (debug) { log.warn "inputIt: preference ${param} is boolean value ${preference} - skipping it for now!" } ; return [:] } } // library marker kkossev.deviceProfileLibV4, line 1028
    catch (e) { if (debug) { log.warn "inputIt: exception ${e} caught while checking for boolean values preference ${param} value ${preference}" } ; return [:] } // library marker kkossev.deviceProfileLibV4, line 1029
    /* // library marker kkossev.deviceProfileLibV4, line 1030
    // TODO - check if this is neccessary? isTuyaDP is not defined! // library marker kkossev.deviceProfileLibV4, line 1031
    try { isTuyaDP = preference.isNumber() } // library marker kkossev.deviceProfileLibV4, line 1032
    catch (e) { if (debug) { log.warn "inputIt: exception ${e} caught while checking isNumber() preference ${param} value ${preference}" } ; return [:]  } // library marker kkossev.deviceProfileLibV4, line 1033
    */ // library marker kkossev.deviceProfileLibV4, line 1034
    //if (debug) log.debug "inputIt: preference ${param} found. value is ${preference} isTuyaDP=${isTuyaDP}" // library marker kkossev.deviceProfileLibV4, line 1035
    foundMap = getPreferencesMapByName(param) // library marker kkossev.deviceProfileLibV4, line 1036
    //if (debug) log.debug "foundMap = ${foundMap}" // library marker kkossev.deviceProfileLibV4, line 1037
    if (foundMap == null || foundMap?.isEmpty()) { if (debug) { log.warn "inputIt: map not found for param '${param}'!" } ; return [:]  } // library marker kkossev.deviceProfileLibV4, line 1038
    if (foundMap.rw != 'rw') { if (debug) { log.warn "inputIt: param '${param}' is read only!" } ; return [:]  } // library marker kkossev.deviceProfileLibV4, line 1039
    if (foundMap.advanced != null && foundMap.advanced == true && settings.advancedOptions != true) { // library marker kkossev.deviceProfileLibV4, line 1040
        if (debug) { log.debug "inputIt: param '${param}' is advanced!" } // library marker kkossev.deviceProfileLibV4, line 1041
        return [:] // library marker kkossev.deviceProfileLibV4, line 1042
    } // library marker kkossev.deviceProfileLibV4, line 1043
    input.name = foundMap.name // library marker kkossev.deviceProfileLibV4, line 1044
    input.type = foundMap.type    // bool, enum, number, decimal // library marker kkossev.deviceProfileLibV4, line 1045
    input.title = foundMap.title // library marker kkossev.deviceProfileLibV4, line 1046
    //input.description = (foundMap.description ?: foundMap.title)?.replaceAll(/<\/?b>/, '')  // if description is not defined, use the title // library marker kkossev.deviceProfileLibV4, line 1047
    input.description = foundMap.description ?: ''   // if description is not defined, skip it // library marker kkossev.deviceProfileLibV4, line 1048
    if (input.type in ['number', 'decimal']) { // library marker kkossev.deviceProfileLibV4, line 1049
        if (foundMap.min != null && foundMap.max != null) { // library marker kkossev.deviceProfileLibV4, line 1050
            //input.range = "${foundMap.min}..${foundMap.max}" // library marker kkossev.deviceProfileLibV4, line 1051
            input.range = "${Math.floor(foundMap.min) as int}..${Math.ceil(foundMap.max) as int}" // library marker kkossev.deviceProfileLibV4, line 1052
        } // library marker kkossev.deviceProfileLibV4, line 1053
        if (input.range != null && input.description != null) { // library marker kkossev.deviceProfileLibV4, line 1054
            if (input.description != '') { input.description += '<br>' } // library marker kkossev.deviceProfileLibV4, line 1055
            input.description += "<i>Range: ${input.range}</i>" // library marker kkossev.deviceProfileLibV4, line 1056
            if (foundMap.unit != null && foundMap.unit != '') { // library marker kkossev.deviceProfileLibV4, line 1057
                input.description += " <i>(${foundMap.unit})</i>" // library marker kkossev.deviceProfileLibV4, line 1058
            } // library marker kkossev.deviceProfileLibV4, line 1059
        } // library marker kkossev.deviceProfileLibV4, line 1060
    } // library marker kkossev.deviceProfileLibV4, line 1061
    /* groovylint-disable-next-line SpaceAfterClosingBrace */ // library marker kkossev.deviceProfileLibV4, line 1062
    else if (input.type == 'enum') { // library marker kkossev.deviceProfileLibV4, line 1063
        input.options = foundMap.map // library marker kkossev.deviceProfileLibV4, line 1064
    }/* // library marker kkossev.deviceProfileLibV4, line 1065
    else if (input.type == "bool") { // library marker kkossev.deviceProfileLibV4, line 1066
        input.options = ["true", "false"] // library marker kkossev.deviceProfileLibV4, line 1067
    }*/ // library marker kkossev.deviceProfileLibV4, line 1068
    else { // library marker kkossev.deviceProfileLibV4, line 1069
        if (debug) { log.warn "inputIt: unsupported type ${input.type} for param '${param}'!" } // library marker kkossev.deviceProfileLibV4, line 1070
        return [:] // library marker kkossev.deviceProfileLibV4, line 1071
    } // library marker kkossev.deviceProfileLibV4, line 1072
    if (foundMap.defVal != null) { // library marker kkossev.deviceProfileLibV4, line 1073
        input.defaultValue = foundMap.defVal // library marker kkossev.deviceProfileLibV4, line 1074
    } // library marker kkossev.deviceProfileLibV4, line 1075
    return input // library marker kkossev.deviceProfileLibV4, line 1076
} // library marker kkossev.deviceProfileLibV4, line 1077

/** // library marker kkossev.deviceProfileLibV4, line 1079
 * Returns the device name and profile based on the device model and manufacturer. // library marker kkossev.deviceProfileLibV4, line 1080
 * @param model The device model (optional). If not provided, it will be retrieved from the device data value. // library marker kkossev.deviceProfileLibV4, line 1081
 * @param manufacturer The device manufacturer (optional). If not provided, it will be retrieved from the device data value. // library marker kkossev.deviceProfileLibV4, line 1082
 * @return A list containing the device name and profile. // library marker kkossev.deviceProfileLibV4, line 1083
 */ // library marker kkossev.deviceProfileLibV4, line 1084
public List<String> getDeviceNameAndProfile(String model=null, String manufacturer=null) { // library marker kkossev.deviceProfileLibV4, line 1085
    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 1086
    String deviceName = UNKNOWN, deviceProfile = UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1087
    String deviceModel        = model != null ? model : device.getDataValue('model') ?: UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1088
    String deviceManufacturer = manufacturer != null ? manufacturer : device.getDataValue('manufacturer') ?: UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1089
    Map profiles = getDeviceProfilesSource()  // Use custom or standard profiles // library marker kkossev.deviceProfileLibV4, line 1090
    logDebug "getDeviceNameAndProfile: model=${deviceModel} manufacturer=${deviceManufacturer} profiles=${profiles != null}" // library marker kkossev.deviceProfileLibV4, line 1091

    if (profiles != null && !profiles.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 1093
        // explicit loops (not .each{}) so 'return' here exits the whole method on first match - // library marker kkossev.deviceProfileLibV4, line 1094
        // closure 'return' inside nested .each only exits the innermost closure, causing last-match-wins on duplicate fingerprints // library marker kkossev.deviceProfileLibV4, line 1095
        for (profileEntry in profiles) { // library marker kkossev.deviceProfileLibV4, line 1096
            String profileName = profileEntry.key as String // library marker kkossev.deviceProfileLibV4, line 1097
            Map profileMap = profileEntry.value as Map // library marker kkossev.deviceProfileLibV4, line 1098
            for (fingerprint in (profileMap.fingerprints ?: [])) { // library marker kkossev.deviceProfileLibV4, line 1099
                //log.trace "getDeviceNameAndProfile: checking profileName=${profileName} fingerprint=${fingerprint}" // library marker kkossev.deviceProfileLibV4, line 1100
                if (fingerprint.model == deviceModel && fingerprint.manufacturer == deviceManufacturer) { // library marker kkossev.deviceProfileLibV4, line 1101
                    deviceProfile = profileName // library marker kkossev.deviceProfileLibV4, line 1102
                    deviceName = fingerprint.deviceJoinName ?: profileMap.description ?: UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1103
                    logDebug "getDeviceNameAndProfile: <b>found exact match</b> for model ${deviceModel} manufacturer ${deviceManufacturer} : <b>profileName=${deviceProfile}</b> deviceName =${deviceName}" // library marker kkossev.deviceProfileLibV4, line 1104
                    return [deviceName, deviceProfile] // library marker kkossev.deviceProfileLibV4, line 1105
                } // library marker kkossev.deviceProfileLibV4, line 1106
            } // library marker kkossev.deviceProfileLibV4, line 1107
        } // library marker kkossev.deviceProfileLibV4, line 1108
    } // library marker kkossev.deviceProfileLibV4, line 1109
    logWarn "getDeviceNameAndProfile: <b>NOT FOUND!</b> deviceName =${deviceName} profileName=${deviceProfile} for model ${deviceModel} manufacturer ${deviceManufacturer}" // library marker kkossev.deviceProfileLibV4, line 1110
    return [deviceName, deviceProfile] // library marker kkossev.deviceProfileLibV4, line 1111
} // library marker kkossev.deviceProfileLibV4, line 1112

// UNKNOWN is not a final result - it means detection hasn't succeeded yet (missing metadata at pairing time, // library marker kkossev.deviceProfileLibV4, line 1114
// profiles not loaded yet, or a transient failure). Treat it the same as null so retries keep happening // library marker kkossev.deviceProfileLibV4, line 1115
// on every init/reload path instead of getting stuck forever after the first failed attempt. // library marker kkossev.deviceProfileLibV4, line 1116
// Must be public (not private): called from the driver's customInitializeVars(), a different #include'd // library marker kkossev.deviceProfileLibV4, line 1117
// file/trait - Hubitat composes driver+libraries as separate traits, and a trait's private methods are // library marker kkossev.deviceProfileLibV4, line 1118
// not visible outside that trait, so a private declaration here throws MissingMethodException when called // library marker kkossev.deviceProfileLibV4, line 1119
// from the driver (confirmed on-hub: only failed from customInitializeVars(), not from same-file callers). // library marker kkossev.deviceProfileLibV4, line 1120
public boolean shouldDetectDeviceProfile() { // library marker kkossev.deviceProfileLibV4, line 1121
    String currentProfile = state?.deviceProfile // library marker kkossev.deviceProfileLibV4, line 1122
    return currentProfile == null || currentProfile == '' || currentProfile == UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1123
} // library marker kkossev.deviceProfileLibV4, line 1124

// called from  initializeVars( fullInit = true) // library marker kkossev.deviceProfileLibV4, line 1126
public void setDeviceNameAndProfile(String model=null, String manufacturer=null) { // library marker kkossev.deviceProfileLibV4, line 1127
    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 1128

    // Store previous profile for change detection // library marker kkossev.deviceProfileLibV4, line 1130
    String previousProfile = getDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1131
    logDebug "setDeviceNameAndProfile: calling getDeviceNameAndProfile(${model}, ${manufacturer}) previousProfile = ${previousProfile}" // library marker kkossev.deviceProfileLibV4, line 1132
    def (String deviceName, String deviceProfile) = getDeviceNameAndProfile(model, manufacturer) // library marker kkossev.deviceProfileLibV4, line 1133
    logDebug "setDeviceNameAndProfile: returned deviceName=${deviceName} deviceProfile=${deviceProfile} previousProfile = ${previousProfile}" // library marker kkossev.deviceProfileLibV4, line 1134
    String dataValueModel = model != null ? model : device.getDataValue('model') ?: UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1135
    String dataValueManufacturer  = manufacturer != null ? manufacturer : device.getDataValue('manufacturer') ?: UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1136
    if (deviceProfile == null || deviceProfile == UNKNOWN) { // library marker kkossev.deviceProfileLibV4, line 1137
        logInfo "setDeviceNameAndProfile: unknown model ${dataValueModel} manufacturer ${dataValueManufacturer} previousProfile = ${previousProfile} -> setting state.deviceProfile = UNKNOWN" // library marker kkossev.deviceProfileLibV4, line 1138
        // don't change the device name when unknown // library marker kkossev.deviceProfileLibV4, line 1139
        state.deviceProfile = UNKNOWN // library marker kkossev.deviceProfileLibV4, line 1140
    } // library marker kkossev.deviceProfileLibV4, line 1141
    logDebug "setDeviceNameAndProfile: deviceName=${deviceName} model=${dataValueModel} manufacturer=${dataValueManufacturer} previousProfile = ${previousProfile}" // library marker kkossev.deviceProfileLibV4, line 1142
    if (deviceName != null && deviceName != UNKNOWN) { // library marker kkossev.deviceProfileLibV4, line 1143
        device.setName(deviceName) // library marker kkossev.deviceProfileLibV4, line 1144
        state.deviceProfile = deviceProfile // library marker kkossev.deviceProfileLibV4, line 1145
        device.updateSetting('forcedProfile', [value:g_deviceProfilesV4[deviceProfile]?.description, type:'enum']) // library marker kkossev.deviceProfileLibV4, line 1146
        // Remember that WE set forcedProfile to this value, so a later stale/unchanged forcedProfile // library marker kkossev.deviceProfileLibV4, line 1147
        // (e.g. left over from a previous device that used to occupy this DNI) is not mistaken for a // library marker kkossev.deviceProfileLibV4, line 1148
        // deliberate user override and allowed to clobber a fresh, correct fingerprint match - see customUpdated(). // library marker kkossev.deviceProfileLibV4, line 1149
        // Two mechanisms, because Hubitat's 'settings' binding does NOT reflect updateSetting()/removeSetting() // library marker kkossev.deviceProfileLibV4, line 1150
        // calls made earlier in the SAME script execution (confirmed: during loadAllDefaults(), settings.forcedProfile // library marker kkossev.deviceProfileLibV4, line 1151
        // still reads the pre-deletion stale value all the way through, even after deleteAllSettings() ran): // library marker kkossev.deviceProfileLibV4, line 1152
        //  - autoDetectedAt: same-execution signal (time of detection), read-and-cleared by customUpdated() - robust even when // library marker kkossev.deviceProfileLibV4, line 1153
        //    'settings' itself is stale within this run (covers the loadAllDefaults() case). // library marker kkossev.deviceProfileLibV4, line 1154
        //  - lastAutoSyncedProfile: cross-execution signal for the normal case (detection happened in an earlier, // library marker kkossev.deviceProfileLibV4, line 1155
        //    separate execution, and this is a later standalone Save Preferences where 'settings' IS fresh). // library marker kkossev.deviceProfileLibV4, line 1156
        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 1157
        state.profilesV4['lastAutoSyncedProfile'] = deviceProfile // library marker kkossev.deviceProfileLibV4, line 1158
        state.profilesV4['autoDetectedAt'] = now() // library marker kkossev.deviceProfileLibV4, line 1159
        logInfo "device model ${dataValueModel} manufacturer ${dataValueManufacturer} was set to : <b>deviceProfile=${deviceProfile} : deviceName=${deviceName}</b>" // library marker kkossev.deviceProfileLibV4, line 1160

        // Clear any stale WARNING attribute since we successfully set the profile // library marker kkossev.deviceProfileLibV4, line 1162
        device.deleteCurrentState('WARNING') // library marker kkossev.deviceProfileLibV4, line 1163

        // V4 Profile Management: Handle profile loading and changes // library marker kkossev.deviceProfileLibV4, line 1165
        if (this.hasProperty('g_currentProfilesV4')) { // library marker kkossev.deviceProfileLibV4, line 1166
            String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 1167

            // Detect profile change // library marker kkossev.deviceProfileLibV4, line 1169
            if (previousProfile != deviceProfile && previousProfile != 'UNKNOWN') { // library marker kkossev.deviceProfileLibV4, line 1170
                logInfo "Profile changed from '${previousProfile}' to '${deviceProfile}' - clearing old profile data for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 1171
                g_currentProfilesV4.remove(dni) // library marker kkossev.deviceProfileLibV4, line 1172
            } // library marker kkossev.deviceProfileLibV4, line 1173

            // Ensure current profile is loaded // library marker kkossev.deviceProfileLibV4, line 1175
            ensureCurrentProfileLoaded() // library marker kkossev.deviceProfileLibV4, line 1176
        } // library marker kkossev.deviceProfileLibV4, line 1177
    } else { // library marker kkossev.deviceProfileLibV4, line 1178
        logInfo "setDeviceNameAndProfile: deviceName=${deviceName} : device model ${dataValueModel} manufacturer ${dataValueManufacturer} was not found!" // library marker kkossev.deviceProfileLibV4, line 1179
    } // library marker kkossev.deviceProfileLibV4, line 1180
} // library marker kkossev.deviceProfileLibV4, line 1181

public List<String> refreshFromConfigureReadList(List<String> refreshList) { // library marker kkossev.deviceProfileLibV4, line 1183
    logDebug "refreshFromConfigureReadList(${refreshList})" // library marker kkossev.deviceProfileLibV4, line 1184
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 1185
    if (refreshList != null && !refreshList.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 1186
        //List<String> refreshList = DEVICE.refresh // library marker kkossev.deviceProfileLibV4, line 1187
        for (String k : refreshList) { // library marker kkossev.deviceProfileLibV4, line 1188
            k = k.replaceAll('\\[|\\]', '') // library marker kkossev.deviceProfileLibV4, line 1189
            if (k != null) { // library marker kkossev.deviceProfileLibV4, line 1190
                // check whether the string in the refreshList matches an attribute name in the DEVICE.attributes list // library marker kkossev.deviceProfileLibV4, line 1191
                Map map = DEVICE.attributes.find { it.name == k } // library marker kkossev.deviceProfileLibV4, line 1192
                if (map != null) { // library marker kkossev.deviceProfileLibV4, line 1193
                    Map mfgCode = map.mfgCode != null ? ['mfgCode':map.mfgCode] : [:] // library marker kkossev.deviceProfileLibV4, line 1194
                    cmds += zigbee.readAttribute(hubitat.helper.HexUtils.hexStringToInt((map.at).split(':')[0]), hubitat.helper.HexUtils.hexStringToInt((map.at).split(':')[1]), mfgCode, delay = 100) // library marker kkossev.deviceProfileLibV4, line 1195
                } // library marker kkossev.deviceProfileLibV4, line 1196
                // check whether the string in the refreshList matches a method defined somewhere in the code // library marker kkossev.deviceProfileLibV4, line 1197
                if (this.respondsTo(k)) { // library marker kkossev.deviceProfileLibV4, line 1198
                    cmds += this."${k}"() // library marker kkossev.deviceProfileLibV4, line 1199
                } // library marker kkossev.deviceProfileLibV4, line 1200
            } // library marker kkossev.deviceProfileLibV4, line 1201
        } // library marker kkossev.deviceProfileLibV4, line 1202
    } // library marker kkossev.deviceProfileLibV4, line 1203
    return cmds // library marker kkossev.deviceProfileLibV4, line 1204
} // library marker kkossev.deviceProfileLibV4, line 1205

// called from customRefresh() in the device drivers // library marker kkossev.deviceProfileLibV4, line 1207
public List<String> refreshFromDeviceProfileList() { // library marker kkossev.deviceProfileLibV4, line 1208
    logDebug 'refreshFromDeviceProfileList()' // library marker kkossev.deviceProfileLibV4, line 1209
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 1210
    if (DEVICE?.refresh != null) { // library marker kkossev.deviceProfileLibV4, line 1211
        List<String> refreshList = DEVICE.refresh // library marker kkossev.deviceProfileLibV4, line 1212
        for (String k : refreshList) { // library marker kkossev.deviceProfileLibV4, line 1213
            k = k.replaceAll('\\[|\\]', '') // library marker kkossev.deviceProfileLibV4, line 1214
            if (k != null) { // library marker kkossev.deviceProfileLibV4, line 1215
                // check whether the string in the refreshList matches an attribute name in the DEVICE.attributes list // library marker kkossev.deviceProfileLibV4, line 1216
                Map map = DEVICE.attributes.find { it.name == k } // library marker kkossev.deviceProfileLibV4, line 1217
                if (map != null) { // library marker kkossev.deviceProfileLibV4, line 1218
                    Map mfgCode = map.mfgCode != null ? ['mfgCode':map.mfgCode] : [:] // library marker kkossev.deviceProfileLibV4, line 1219
                    cmds += zigbee.readAttribute(hubitat.helper.HexUtils.hexStringToInt((map.at).split(':')[0]), hubitat.helper.HexUtils.hexStringToInt((map.at).split(':')[1]), mfgCode, delay = 100) // library marker kkossev.deviceProfileLibV4, line 1220
                } // library marker kkossev.deviceProfileLibV4, line 1221
                // check whether the string in the refreshList matches a method defined somewhere in the code // library marker kkossev.deviceProfileLibV4, line 1222
                if (this.respondsTo(k)) { // library marker kkossev.deviceProfileLibV4, line 1223
                    cmds += this."${k}"() // library marker kkossev.deviceProfileLibV4, line 1224
                } // library marker kkossev.deviceProfileLibV4, line 1225
            } // library marker kkossev.deviceProfileLibV4, line 1226
        } // library marker kkossev.deviceProfileLibV4, line 1227
    } // library marker kkossev.deviceProfileLibV4, line 1228
    return cmds // library marker kkossev.deviceProfileLibV4, line 1229
} // library marker kkossev.deviceProfileLibV4, line 1230

// TODO! - remove? // library marker kkossev.deviceProfileLibV4, line 1232
List<String> refreshDeviceProfile() { // library marker kkossev.deviceProfileLibV4, line 1233
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 1234
    if (cmds == []) { cmds = ['delay 299'] } // library marker kkossev.deviceProfileLibV4, line 1235
    logDebug "refreshDeviceProfile() : ${cmds}" // library marker kkossev.deviceProfileLibV4, line 1236
    return cmds // library marker kkossev.deviceProfileLibV4, line 1237
} // library marker kkossev.deviceProfileLibV4, line 1238

// TODO ! - remove? // library marker kkossev.deviceProfileLibV4, line 1240
List<String> configureDeviceProfile() { // library marker kkossev.deviceProfileLibV4, line 1241
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 1242
    logDebug "configureDeviceProfile() : ${cmds}" // library marker kkossev.deviceProfileLibV4, line 1243
    if (cmds == []) { cmds = ['delay 299'] } // library marker kkossev.deviceProfileLibV4, line 1244
    return cmds // library marker kkossev.deviceProfileLibV4, line 1245
} // library marker kkossev.deviceProfileLibV4, line 1246

// TODO! - remove? // library marker kkossev.deviceProfileLibV4, line 1248
List<String> initializeDeviceProfile() { // library marker kkossev.deviceProfileLibV4, line 1249
    List<String> cmds = [] // library marker kkossev.deviceProfileLibV4, line 1250
    logDebug "initializeDeviceProfile() : ${cmds}" // library marker kkossev.deviceProfileLibV4, line 1251
    if (cmds == []) { cmds = ['delay 299',] } // library marker kkossev.deviceProfileLibV4, line 1252
    return cmds // library marker kkossev.deviceProfileLibV4, line 1253
} // library marker kkossev.deviceProfileLibV4, line 1254

/** // library marker kkossev.deviceProfileLibV4, line 1256
 * Clears the customJSON attribute if custom profile is not being used // library marker kkossev.deviceProfileLibV4, line 1257
 * Should be called when reverting to standard profiles // library marker kkossev.deviceProfileLibV4, line 1258
 */ // library marker kkossev.deviceProfileLibV4, line 1259
private void clearCustomJSONAttribute() { // library marker kkossev.deviceProfileLibV4, line 1260
    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 1261
    // Only clear if this device doesn't have custom profiles loaded // library marker kkossev.deviceProfileLibV4, line 1262
    if (!g_customProfilesV4?.containsKey(dni) || g_customProfilesV4[dni] == null) { // library marker kkossev.deviceProfileLibV4, line 1263
        device.deleteCurrentState('customJSON') // library marker kkossev.deviceProfileLibV4, line 1264
        logDebug "clearCustomJSONAttribute: cleared customJSON attribute for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 1265
    } // library marker kkossev.deviceProfileLibV4, line 1266
} // library marker kkossev.deviceProfileLibV4, line 1267

public void deviceProfileInitializeVars(boolean fullInit=false) { // library marker kkossev.deviceProfileLibV4, line 1269
    logDebug "deviceProfileInitializeVars(${fullInit})" // library marker kkossev.deviceProfileLibV4, line 1270
    // Eager loading during initialization // library marker kkossev.deviceProfileLibV4, line 1271
    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 1272
    if (shouldDetectDeviceProfile()) { // library marker kkossev.deviceProfileLibV4, line 1273
        setDeviceNameAndProfile() // library marker kkossev.deviceProfileLibV4, line 1274
    } // library marker kkossev.deviceProfileLibV4, line 1275
} // library marker kkossev.deviceProfileLibV4, line 1276

public void initEventsDeviceProfile(boolean fullInit=false) { // library marker kkossev.deviceProfileLibV4, line 1278
    String ps = DEVICE?.device?.powerSource // library marker kkossev.deviceProfileLibV4, line 1279
    logDebug "initEventsDeviceProfile(${fullInit}) for deviceProfile=${state.deviceProfile} DEVICE?.device?.powerSource=${ps} ps.isEmpty()=${ps?.isEmpty()}" // library marker kkossev.deviceProfileLibV4, line 1280
    if (ps != null && !ps.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 1281
        sendEvent(name: 'powerSource', value: ps, descriptionText: "Power Source set to '${ps}'", type: 'digital') // library marker kkossev.deviceProfileLibV4, line 1282
    } // library marker kkossev.deviceProfileLibV4, line 1283
} // library marker kkossev.deviceProfileLibV4, line 1284

///////////////////////////// Tuya DPs ///////////////////////////////// // library marker kkossev.deviceProfileLibV4, line 1286

// // library marker kkossev.deviceProfileLibV4, line 1288
// called from parse() // library marker kkossev.deviceProfileLibV4, line 1289
// returns: true  - do not process this message if the spammy DP is defined in the spammyDPsToIgnore element of the active Device Profile // library marker kkossev.deviceProfileLibV4, line 1290
//          false - the processing can continue // library marker kkossev.deviceProfileLibV4, line 1291
// // library marker kkossev.deviceProfileLibV4, line 1292
public boolean isSpammyDPsToIgnore(Map descMap) { // library marker kkossev.deviceProfileLibV4, line 1293
    //log.trace "isSpammyDPsToIgnore: ${state.deviceProfile == 'TS0225_LINPTECH_RADAR'} ${descMap.cluster == 'E002'} ${descMap.attrId == 'E00A'} ${settings?.ignoreDistance == true}" // library marker kkossev.deviceProfileLibV4, line 1294
    if (state.deviceProfile == 'TS0225_LINPTECH_RADAR' && descMap.cluster == 'E002' && descMap.attrId == 'E00A' && settings?.ignoreDistance == true) { return true } // library marker kkossev.deviceProfileLibV4, line 1295
    if (!(descMap?.clusterId == 'EF00' && (descMap?.command in ['01', '02']))) { return false } // library marker kkossev.deviceProfileLibV4, line 1296
    if (descMap?.data?.size <= 2) { return false } // library marker kkossev.deviceProfileLibV4, line 1297
    int dp =  zigbee.convertHexToInt(descMap.data[2]) // library marker kkossev.deviceProfileLibV4, line 1298
    Map currentProfile = getCurrentDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1299
    List spammyList = currentProfile?.spammyDPsToIgnore as List // library marker kkossev.deviceProfileLibV4, line 1300
    return (spammyList != null && (dp in spammyList) && ((settings?.ignoreDistance ?: false) == true)) // library marker kkossev.deviceProfileLibV4, line 1301
} // library marker kkossev.deviceProfileLibV4, line 1302

// // library marker kkossev.deviceProfileLibV4, line 1304
// called from processTuyaDP(), processTuyaDPfromDeviceProfile(), isChattyDeviceReport() // library marker kkossev.deviceProfileLibV4, line 1305
// returns: true  - do not generate Debug log messages if the chatty DP is defined in the spammyDPsToNotTrace element of the active Device Profile // library marker kkossev.deviceProfileLibV4, line 1306
//          false - debug logs can be generated // library marker kkossev.deviceProfileLibV4, line 1307
// // library marker kkossev.deviceProfileLibV4, line 1308
public boolean isSpammyDPsToNotTrace(Map descMap) { // library marker kkossev.deviceProfileLibV4, line 1309
    //log.trace "isSpammyDPsToNotTrace: ${state.deviceProfile == 'TS0225_LINPTECH_RADAR'} ${descMap.cluster == 'E002'} ${descMap.attrId == 'E00A'} ${settings?.ignoreDistance == true}" // library marker kkossev.deviceProfileLibV4, line 1310
    if (state.deviceProfile == 'TS0225_LINPTECH_RADAR' && descMap.cluster == 'E002' && descMap.attrId == 'E00A' && settings?.ignoreDistance == true) { return true } // library marker kkossev.deviceProfileLibV4, line 1311
    if (!(descMap?.clusterId == 'EF00' && (descMap?.command in ['01', '02']))) { return false } // library marker kkossev.deviceProfileLibV4, line 1312
    if (descMap?.data?.size <= 2) { return false } // library marker kkossev.deviceProfileLibV4, line 1313
    int dp = zigbee.convertHexToInt(descMap.data[2]) // library marker kkossev.deviceProfileLibV4, line 1314
    Map currentProfile = getCurrentDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1315
    List spammyList = currentProfile?.spammyDPsToNotTrace as List // library marker kkossev.deviceProfileLibV4, line 1316
    return (spammyList != null && (dp in spammyList)) // library marker kkossev.deviceProfileLibV4, line 1317
} // library marker kkossev.deviceProfileLibV4, line 1318

// all DPs are spammy - sent periodically! (this function is not used?) // library marker kkossev.deviceProfileLibV4, line 1320
public boolean isSpammyDeviceProfile() { // library marker kkossev.deviceProfileLibV4, line 1321
    Map currentProfile = getCurrentDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1322
    if (!currentProfile) { return false } // library marker kkossev.deviceProfileLibV4, line 1323
    Boolean isSpammy = currentProfile?.device?.isSpammy ?: false // library marker kkossev.deviceProfileLibV4, line 1324
    return isSpammy // library marker kkossev.deviceProfileLibV4, line 1325
} // library marker kkossev.deviceProfileLibV4, line 1326

/* groovylint-disable-next-line UnusedMethodParameter */ // library marker kkossev.deviceProfileLibV4, line 1328
private List<Object> compareAndConvertStrings(final Map foundItem, String tuyaValue, String hubitatValue) { // library marker kkossev.deviceProfileLibV4, line 1329
    //logTrace "compareAndConvertStrings: tuyaValue='${tuyaValue}' hubitatValue='${hubitatValue}'" // library marker kkossev.deviceProfileLibV4, line 1330
    String convertedValue = tuyaValue ?: "" // library marker kkossev.deviceProfileLibV4, line 1331
    boolean isEqual // library marker kkossev.deviceProfileLibV4, line 1332
    if (hubitatValue == null || tuyaValue == null) { // library marker kkossev.deviceProfileLibV4, line 1333
        // Per requirement: any null hubitatValue forces inequality, regardless of tuyaValue // library marker kkossev.deviceProfileLibV4, line 1334
        isEqual = false // library marker kkossev.deviceProfileLibV4, line 1335
    } else { // library marker kkossev.deviceProfileLibV4, line 1336
        // Safe comparison (may yield true only if hubitatValue non-null and matches tuyaValue) // library marker kkossev.deviceProfileLibV4, line 1337
        isEqual = ((tuyaValue as String) == (hubitatValue as String)) // library marker kkossev.deviceProfileLibV4, line 1338
    } // library marker kkossev.deviceProfileLibV4, line 1339
    if (foundItem?.scale != null && !(foundItem.scale in [0, 1])) { // library marker kkossev.deviceProfileLibV4, line 1340
        logTrace "compareAndConvertStrings: scale=${foundItem.scale} tuyaValue=${tuyaValue} convertedValue=${convertedValue} hubitatValue=${hubitatValue} isEqual=${isEqual}" // library marker kkossev.deviceProfileLibV4, line 1341
    } // library marker kkossev.deviceProfileLibV4, line 1342
    return [isEqual, convertedValue] // library marker kkossev.deviceProfileLibV4, line 1343
} // library marker kkossev.deviceProfileLibV4, line 1344

private List<Object> compareAndConvertNumbers(final Map foundItem, int tuyaValue, int hubitatValue) { // library marker kkossev.deviceProfileLibV4, line 1346
    Integer convertedValue // library marker kkossev.deviceProfileLibV4, line 1347
    boolean isEqual // library marker kkossev.deviceProfileLibV4, line 1348
    if (foundItem?.scale == null || foundItem?.scale == 0 || foundItem?.scale == 1) {    // compare as integer // library marker kkossev.deviceProfileLibV4, line 1349
        convertedValue = tuyaValue as int // library marker kkossev.deviceProfileLibV4, line 1350
    } // library marker kkossev.deviceProfileLibV4, line 1351
    else { // library marker kkossev.deviceProfileLibV4, line 1352
        convertedValue  = ((tuyaValue as double) / (foundItem.scale as double)) as int // library marker kkossev.deviceProfileLibV4, line 1353
    } // library marker kkossev.deviceProfileLibV4, line 1354
    isEqual = ((convertedValue as int) == (hubitatValue as int)) // library marker kkossev.deviceProfileLibV4, line 1355
    return [isEqual, convertedValue] // library marker kkossev.deviceProfileLibV4, line 1356
} // library marker kkossev.deviceProfileLibV4, line 1357

private List<Object> compareAndConvertDecimals(final Map foundItem, double tuyaValue, double hubitatValue) { // library marker kkossev.deviceProfileLibV4, line 1359
    Double convertedValue // library marker kkossev.deviceProfileLibV4, line 1360
    boolean isEqual // library marker kkossev.deviceProfileLibV4, line 1361
    if (foundItem?.scale == null || foundItem?.scale == 0 || foundItem?.scale == 1) { // library marker kkossev.deviceProfileLibV4, line 1362
        convertedValue = tuyaValue as double // library marker kkossev.deviceProfileLibV4, line 1363
    } // library marker kkossev.deviceProfileLibV4, line 1364
    else { // library marker kkossev.deviceProfileLibV4, line 1365
        convertedValue = (tuyaValue as double) / (foundItem.scale as double) // library marker kkossev.deviceProfileLibV4, line 1366
    } // library marker kkossev.deviceProfileLibV4, line 1367
    isEqual = Math.abs((convertedValue as double) - (hubitatValue as double)) < 0.001 // library marker kkossev.deviceProfileLibV4, line 1368
    logTrace  "compareAndConvertDecimals: tuyaValue=${tuyaValue} foundItem.scale=${foundItem.scale} convertedValue=${convertedValue} to hubitatValue=${hubitatValue} isEqual=${isEqual}" // library marker kkossev.deviceProfileLibV4, line 1369
    return [isEqual, convertedValue] // library marker kkossev.deviceProfileLibV4, line 1370
} // library marker kkossev.deviceProfileLibV4, line 1371

/* groovylint-disable-next-line MethodParameterTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 1373
private List<Object> compareAndConvertEnumKeys(final Map foundItem, int tuyaValue, hubitatValue) { // library marker kkossev.deviceProfileLibV4, line 1374
    //logTrace "compareAndConvertEnumKeys: tuyaValue=${tuyaValue} hubitatValue=${hubitatValue}" // library marker kkossev.deviceProfileLibV4, line 1375
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1376
    def convertedValue // library marker kkossev.deviceProfileLibV4, line 1377
    if (foundItem?.scale == null || foundItem?.scale == 0 || foundItem?.scale == 1) { // library marker kkossev.deviceProfileLibV4, line 1378
        convertedValue = tuyaValue as int // library marker kkossev.deviceProfileLibV4, line 1379
        isEqual = ((convertedValue as int) == (safeToInt(hubitatValue))) // library marker kkossev.deviceProfileLibV4, line 1380
    } // library marker kkossev.deviceProfileLibV4, line 1381
    else {  // scaled value - divide by scale // library marker kkossev.deviceProfileLibV4, line 1382
        double hubitatSafeValue = safeToDouble(hubitatValue, -1.0) // library marker kkossev.deviceProfileLibV4, line 1383
        convertedValue = (tuyaValue as double) / (foundItem.scale as double) // library marker kkossev.deviceProfileLibV4, line 1384
        if (hubitatSafeValue == -1.0) { // library marker kkossev.deviceProfileLibV4, line 1385
            isEqual = false // library marker kkossev.deviceProfileLibV4, line 1386
        } // library marker kkossev.deviceProfileLibV4, line 1387
        else { // compare as double (float) // library marker kkossev.deviceProfileLibV4, line 1388
            isEqual = Math.abs((convertedValue as double) - (hubitatSafeValue as double)) < 0.001 // library marker kkossev.deviceProfileLibV4, line 1389
        } // library marker kkossev.deviceProfileLibV4, line 1390
    } // library marker kkossev.deviceProfileLibV4, line 1391
    //logTrace  "compareAndConvertEnumKeys:  tuyaValue=${tuyaValue} foundItem.scale=${foundItem.scale} convertedValue=${convertedValue} to hubitatValue=${hubitatValue} isEqual=${isEqual}" // library marker kkossev.deviceProfileLibV4, line 1392
    return [isEqual, convertedValue] // library marker kkossev.deviceProfileLibV4, line 1393
} // library marker kkossev.deviceProfileLibV4, line 1394

/* groovylint-disable-next-line MethodParameterTypeRequired, NoDef */ // library marker kkossev.deviceProfileLibV4, line 1396
private List<Object> compareAndConvertTuyaToHubitatPreferenceValue(final Map foundItem, fncmd, preference) { // library marker kkossev.deviceProfileLibV4, line 1397
    if (foundItem == null || fncmd == null || preference == null) { return [true, 'none'] } // library marker kkossev.deviceProfileLibV4, line 1398
    if (foundItem?.type == null) { return [true, 'none'] } // library marker kkossev.deviceProfileLibV4, line 1399
    boolean isEqual // library marker kkossev.deviceProfileLibV4, line 1400
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1401
    def tuyaValueScaled     // could be integer or float // library marker kkossev.deviceProfileLibV4, line 1402
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1403
    def preferenceValue = settings[foundItem.name] // library marker kkossev.deviceProfileLibV4, line 1404
    switch (foundItem.type) { // library marker kkossev.deviceProfileLibV4, line 1405
        case 'bool' :       // [0:"OFF", 1:"ON"] // library marker kkossev.deviceProfileLibV4, line 1406
            (isEqual, tuyaValueScaled) = compareAndConvertNumbers(foundItem, safeToInt(fncmd), safeToInt(preference)) // library marker kkossev.deviceProfileLibV4, line 1407
            logTrace "compareAndConvertTuyaToHubitatPreferenceValue: bool: preference = ${preference} <b>type=${foundItem.type}</b>  foundItem=${foundItem.name} <b>isEqual=${isEqual}</b> preferenceValue=${preferenceValue} tuyaValueScaled=${tuyaValueScaled} fncmd=${fncmd}" // library marker kkossev.deviceProfileLibV4, line 1408
            break // library marker kkossev.deviceProfileLibV4, line 1409
        case 'enum' :       // [0:"inactive", 1:"active"]   map:['75': '0.75 meters', '150': '1.50 meters', '225': '2.25 meters'] // library marker kkossev.deviceProfileLibV4, line 1410
            Integer scale = (foundItem.scale ?: 0 ) as int // library marker kkossev.deviceProfileLibV4, line 1411
            if (scale != null && scale != 0 && scale != 1) { // library marker kkossev.deviceProfileLibV4, line 1412
                preferenceValue = preferenceValue.toString().replace('[', '').replace(']', '') // library marker kkossev.deviceProfileLibV4, line 1413
                /* groovylint-disable-next-line ParameterReassignment */ // library marker kkossev.deviceProfileLibV4, line 1414
                preference = preference.toString().replace('[', '').replace(']', '') // library marker kkossev.deviceProfileLibV4, line 1415
                logTrace "compareAndConvertTuyaToHubitatPreferenceValue: enum: scale=${scale} fncmd=${fncmd} preference=${preference} preferenceValue=${preferenceValue} safeToDouble(fncmd)=${safeToDouble(fncmd)} safeToDouble(preference)=${safeToDouble(preference)}" // library marker kkossev.deviceProfileLibV4, line 1416
                (isEqual, tuyaValueScaled) = compareAndConvertDecimals(foundItem, safeToDouble(fncmd), safeToDouble(preference)) // library marker kkossev.deviceProfileLibV4, line 1417
            } // library marker kkossev.deviceProfileLibV4, line 1418
            else { // library marker kkossev.deviceProfileLibV4, line 1419
                (isEqual, tuyaValueScaled) = compareAndConvertNumbers(foundItem, safeToInt(fncmd), safeToInt(preference)) // library marker kkossev.deviceProfileLibV4, line 1420
            } // library marker kkossev.deviceProfileLibV4, line 1421
            logTrace "compareAndConvertTuyaToHubitatPreferenceValue: enum: preference = ${preference} <b>type=${foundItem.type}</b>  foundItem=${foundItem.name} <b>isEqual=${isEqual}</b> preferenceValue=${preferenceValue} tuyaValueScaled=${tuyaValueScaled} fncmd=${fncmd}" // library marker kkossev.deviceProfileLibV4, line 1422
            break // library marker kkossev.deviceProfileLibV4, line 1423
        case 'value' :      // depends on foundItem.scale // library marker kkossev.deviceProfileLibV4, line 1424
        case 'number' : // library marker kkossev.deviceProfileLibV4, line 1425
            (isEqual, tuyaValueScaled) = compareAndConvertNumbers(foundItem, safeToInt(fncmd), safeToInt(preference)) // library marker kkossev.deviceProfileLibV4, line 1426
            logTrace "tuyaValue=${fncmd} tuyaValueScaled=${tuyaValueScaled} preferenceValue = ${preference} isEqual=${isEqual}" // library marker kkossev.deviceProfileLibV4, line 1427
            break // library marker kkossev.deviceProfileLibV4, line 1428
       case 'decimal' : // library marker kkossev.deviceProfileLibV4, line 1429
            (isEqual, tuyaValueScaled) = compareAndConvertDecimals(foundItem, safeToDouble(fncmd), safeToDouble(preference)) // library marker kkossev.deviceProfileLibV4, line 1430
            logTrace "comparing as float tuyaValue=${fncmd} foundItem.scale=${foundItem.scale} tuyaValueScaled=${tuyaValueScaled} to preferenceValue = ${preference}" // library marker kkossev.deviceProfileLibV4, line 1431
            break // library marker kkossev.deviceProfileLibV4, line 1432
        default : // library marker kkossev.deviceProfileLibV4, line 1433
            logDebug 'compareAndConvertTuyaToHubitatPreferenceValue: unsupported type %{foundItem.type}' // library marker kkossev.deviceProfileLibV4, line 1434
            return [true, 'none']   // fallback - assume equal // library marker kkossev.deviceProfileLibV4, line 1435
    } // library marker kkossev.deviceProfileLibV4, line 1436
    if (isEqual == false) { // library marker kkossev.deviceProfileLibV4, line 1437
        logDebug "compareAndConvertTuyaToHubitatPreferenceValue: preference = ${preference} <b>type=${foundItem.type}</b>  foundItem=${foundItem.name} <b>isEqual=${isEqual}</b> tuyaValueScaled=${tuyaValueScaled} (scale=${foundItem.scale}) fncmd=${fncmd}" // library marker kkossev.deviceProfileLibV4, line 1438
    } // library marker kkossev.deviceProfileLibV4, line 1439
    // // library marker kkossev.deviceProfileLibV4, line 1440
    return [isEqual, tuyaValueScaled] // library marker kkossev.deviceProfileLibV4, line 1441
} // library marker kkossev.deviceProfileLibV4, line 1442

// // library marker kkossev.deviceProfileLibV4, line 1444
// called from process TuyaDP from DeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1445
// compares the value of the DP foundItem against a Preference with the same name // library marker kkossev.deviceProfileLibV4, line 1446
// returns: (two results!) // library marker kkossev.deviceProfileLibV4, line 1447
//    isEqual : true  - if the Tuya DP value equals to the DP calculated value (no need to update the preference) // library marker kkossev.deviceProfileLibV4, line 1448
//            : true  - if a preference with the same name does not exist (no preference value to update) // library marker kkossev.deviceProfileLibV4, line 1449
//    isEqual : false - the reported DP value is different than the corresponding preference (the preference needs to be updated!) // library marker kkossev.deviceProfileLibV4, line 1450
// // library marker kkossev.deviceProfileLibV4, line 1451
//    hubitatEventValue - the converted DP value, scaled (divided by the scale factor) to match the corresponding preference type value // library marker kkossev.deviceProfileLibV4, line 1452
// // library marker kkossev.deviceProfileLibV4, line 1453
//  TODO: refactor! // library marker kkossev.deviceProfileLibV4, line 1454
// // library marker kkossev.deviceProfileLibV4, line 1455
/* groovylint-disable-next-line MethodParameterTypeRequired, NoDef, UnusedMethodParameter */ // library marker kkossev.deviceProfileLibV4, line 1456
private List<Object> compareAndConvertTuyaToHubitatEventValue(Map foundItem, int fncmd_orig, boolean doNotTrace=false) { // library marker kkossev.deviceProfileLibV4, line 1457
    if (foundItem == null) { return [true, 'none'] } // library marker kkossev.deviceProfileLibV4, line 1458
    if (foundItem.type == null) { return [true, 'none'] } // library marker kkossev.deviceProfileLibV4, line 1459
    int fncmd = fncmd_orig ?: 0 // library marker kkossev.deviceProfileLibV4, line 1460
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1461
    def hubitatEventValue   // could be integer or float or string // library marker kkossev.deviceProfileLibV4, line 1462
    boolean isEqual = false // library marker kkossev.deviceProfileLibV4, line 1463
    switch (foundItem.type) { // library marker kkossev.deviceProfileLibV4, line 1464
        case 'bool' :       // [0:"OFF", 1:"ON"] // library marker kkossev.deviceProfileLibV4, line 1465
            (isEqual, hubitatEventValue) = compareAndConvertStrings(foundItem, foundItem.map[fncmd as String] ?: 'unknown', device.currentValue(foundItem.name) ?: 'unknown') // library marker kkossev.deviceProfileLibV4, line 1466
            break // library marker kkossev.deviceProfileLibV4, line 1467
        case 'enum' :       // [0:"inactive", 1:"active"]  foundItem.map=[75:0.75 meters, 150:1.50 meters, 225:2.25 meters, 300:3.00 meters, 375:3.75 meters, 450:4.50 meters] // library marker kkossev.deviceProfileLibV4, line 1468
            //logTrace "compareAndConvertTuyaToHubitatEventValue: enum: foundItem.scale=${foundItem.scale}, fncmd=${fncmd}, device.currentValue(${foundItem.name})=${(device.currentValue(foundItem.name))} map=${foundItem.map}" // library marker kkossev.deviceProfileLibV4, line 1469
            Object latestEvent = device.currentState(foundItem.name) // library marker kkossev.deviceProfileLibV4, line 1470
            String dataType = latestEvent?.dataType // library marker kkossev.deviceProfileLibV4, line 1471
            //logTrace "latestEvent is ${latestEvent} dataType is ${dataType}" // library marker kkossev.deviceProfileLibV4, line 1472
            // if the attribute is of a type enum, the value is a string. Compare the string values! // library marker kkossev.deviceProfileLibV4, line 1473
            if (dataType == null || dataType == 'ENUM') { // library marker kkossev.deviceProfileLibV4, line 1474
                //logTrace "compareAndConvertTuyaToHubitatEventValue: comparing as string fncmd=${fncmd} foundItem.name=${foundItem.name} foundItem.map=${foundItem.map}" // library marker kkossev.deviceProfileLibV4, line 1475
                String foundItemMapValue = foundItem.map[fncmd as String] ?: 'unknown'      // map indexes are of a type String in g_deviceProfilesV4 !!! // library marker kkossev.deviceProfileLibV4, line 1476
                //String foundItemMapValue = 'unknown' // library marker kkossev.deviceProfileLibV4, line 1477
                //logTrace "foundItem.map[fncmd as String] = ${foundItemMapValue}" // library marker kkossev.deviceProfileLibV4, line 1478
                //logTrace "device.currentValue(${foundItem.name}) = ${device.currentValue(foundItem.name) ?: 'unknown'}" // library marker kkossev.deviceProfileLibV4, line 1479
                (isEqual, hubitatEventValue) = compareAndConvertStrings(foundItem, foundItemMapValue, device.currentValue(foundItem.name) ?: 'unknown') // library marker kkossev.deviceProfileLibV4, line 1480
                //logTrace "compareAndConvertTuyaToHubitatEventValue: after compareAndConvertStrings: isEqual=${isEqual} hubitatEventValue=${hubitatEventValue}" // library marker kkossev.deviceProfileLibV4, line 1481
            } // library marker kkossev.deviceProfileLibV4, line 1482
            else { // library marker kkossev.deviceProfileLibV4, line 1483
                (isEqual, hubitatEventValue) = compareAndConvertEnumKeys(foundItem, fncmd, device.currentValue(foundItem.name)) // library marker kkossev.deviceProfileLibV4, line 1484
            } // library marker kkossev.deviceProfileLibV4, line 1485
            //logTrace "compareAndConvertTuyaToHubitatEventValue: after compareAndConvertStrings: isEqual=${isEqual} hubitatEventValue=${hubitatEventValue}" // library marker kkossev.deviceProfileLibV4, line 1486
            break // library marker kkossev.deviceProfileLibV4, line 1487
        case 'value' :      // depends on foundItem.scale // library marker kkossev.deviceProfileLibV4, line 1488
        case 'number' : // library marker kkossev.deviceProfileLibV4, line 1489
            //logTrace "compareAndConvertTuyaToHubitatEventValue: foundItem.scale=${foundItem.scale} fncmd=${fncmd} device.currentValue(${foundItem.name})=${(device.currentValue(foundItem.name))}" // library marker kkossev.deviceProfileLibV4, line 1490
            (isEqual, hubitatEventValue) = compareAndConvertNumbers(foundItem, safeToInt(fncmd), safeToInt(device.currentValue(foundItem.name))) // library marker kkossev.deviceProfileLibV4, line 1491
            break // library marker kkossev.deviceProfileLibV4, line 1492
        case 'decimal' : // library marker kkossev.deviceProfileLibV4, line 1493
            (isEqual, hubitatEventValue) = compareAndConvertDecimals(foundItem, safeToDouble(fncmd), safeToDouble(device.currentValue(foundItem.name))) // library marker kkossev.deviceProfileLibV4, line 1494
            break // library marker kkossev.deviceProfileLibV4, line 1495
        default : // library marker kkossev.deviceProfileLibV4, line 1496
            logDebug 'compareAndConvertTuyaToHubitatEventValue: unsupported dpType %{foundItem.type}' // library marker kkossev.deviceProfileLibV4, line 1497
            return [true, 'none']   // fallback - assume equal // library marker kkossev.deviceProfileLibV4, line 1498
    } // library marker kkossev.deviceProfileLibV4, line 1499
    //if (!doNotTrace)  log.trace "foundItem=${foundItem.name} <b>isEqual=${isEqual}</b> attrValue=${attrValue} fncmd=${fncmd}  foundItem.scale=${foundItem.scale } valueScaled=${valueScaled} " // library marker kkossev.deviceProfileLibV4, line 1500
    return [isEqual, hubitatEventValue] // library marker kkossev.deviceProfileLibV4, line 1501
} // library marker kkossev.deviceProfileLibV4, line 1502

public Integer preProc(final Map foundItem, int fncmd_orig) { // library marker kkossev.deviceProfileLibV4, line 1504
    Integer fncmd = fncmd_orig // library marker kkossev.deviceProfileLibV4, line 1505
    if (foundItem == null) { return fncmd } // library marker kkossev.deviceProfileLibV4, line 1506
    if (foundItem.preProc == null) { return fncmd } // library marker kkossev.deviceProfileLibV4, line 1507
    String preProcFunction = foundItem.preProc // library marker kkossev.deviceProfileLibV4, line 1508
    //logDebug "preProc: foundItem.preProc = ${preProcFunction}" // library marker kkossev.deviceProfileLibV4, line 1509
    // check if preProc method exists // library marker kkossev.deviceProfileLibV4, line 1510
    if (!this.respondsTo(preProcFunction)) { // library marker kkossev.deviceProfileLibV4, line 1511
        logDebug "preProc: function <b>${preProcFunction}</b> not found" // library marker kkossev.deviceProfileLibV4, line 1512
        return fncmd_orig // library marker kkossev.deviceProfileLibV4, line 1513
    } // library marker kkossev.deviceProfileLibV4, line 1514
    // execute the preProc function // library marker kkossev.deviceProfileLibV4, line 1515
    try { // library marker kkossev.deviceProfileLibV4, line 1516
        fncmd = "$preProcFunction"(fncmd_orig) // library marker kkossev.deviceProfileLibV4, line 1517
    } // library marker kkossev.deviceProfileLibV4, line 1518
    catch (e) { // library marker kkossev.deviceProfileLibV4, line 1519
        logWarn "preProc: Exception '${e}' caught while processing <b>$preProcFunction</b>(<b>$fncmd_orig</b>) (val=${fncmd_orig})" // library marker kkossev.deviceProfileLibV4, line 1520
        return fncmd_orig // library marker kkossev.deviceProfileLibV4, line 1521
    } // library marker kkossev.deviceProfileLibV4, line 1522
    //logDebug "setFunction result is ${fncmd}" // library marker kkossev.deviceProfileLibV4, line 1523
    return fncmd // library marker kkossev.deviceProfileLibV4, line 1524
} // library marker kkossev.deviceProfileLibV4, line 1525

// TODO: refactor! // library marker kkossev.deviceProfileLibV4, line 1527
// called from custom drivers (customParseE002Cluster customParseFC11Cluster customParseOccupancyCluster ...) // library marker kkossev.deviceProfileLibV4, line 1528
// returns true if the DP was processed successfully, false otherwise. // library marker kkossev.deviceProfileLibV4, line 1529
public boolean processClusterAttributeFromDeviceProfile(final Map descMap) { // library marker kkossev.deviceProfileLibV4, line 1530
    logTrace "processClusterAttributeFromDeviceProfile: descMap = ${descMap}" // library marker kkossev.deviceProfileLibV4, line 1531
    if (state.deviceProfile == null)  { logTrace '<b>state.deviceProfile is missing!<b>'; return false } // library marker kkossev.deviceProfileLibV4, line 1532
    if (descMap == null || descMap == [:] || descMap.cluster == null || descMap.attrId == null || descMap.value == null) { logTrace '<b>descMap is missing cluster, attribute or value!<b>'; return false } // library marker kkossev.deviceProfileLibV4, line 1533

    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 1535
    Map currentProfile = getCurrentDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1536
    List<Map> attribMap = currentProfile?.attributes // library marker kkossev.deviceProfileLibV4, line 1537
    if (attribMap == null || attribMap?.isEmpty()) { return false }    // no any attributes are defined in the Device Profile // library marker kkossev.deviceProfileLibV4, line 1538

    String clusterAttribute = "0x${descMap.cluster}:0x${descMap.attrId}" // library marker kkossev.deviceProfileLibV4, line 1540
    int value // library marker kkossev.deviceProfileLibV4, line 1541
    try { // library marker kkossev.deviceProfileLibV4, line 1542
        value = hexStrToUnsignedInt(descMap.value) // library marker kkossev.deviceProfileLibV4, line 1543
    } // library marker kkossev.deviceProfileLibV4, line 1544
    catch (e) { // library marker kkossev.deviceProfileLibV4, line 1545
        logWarn "processClusterAttributeFromDeviceProfile: exception ${e} caught while converting hex value ${descMap.value} to integer" // library marker kkossev.deviceProfileLibV4, line 1546
        return false // library marker kkossev.deviceProfileLibV4, line 1547
    } // library marker kkossev.deviceProfileLibV4, line 1548
    Map foundItem = attribMap.find { it['at'] == clusterAttribute } // library marker kkossev.deviceProfileLibV4, line 1549
    if (foundItem == null || foundItem == [:]) { // library marker kkossev.deviceProfileLibV4, line 1550
        // clusterAttribute was not found in the attributes list for this particular deviceProfile // library marker kkossev.deviceProfileLibV4, line 1551
        // updateStateUnknownclusterAttribute(descMap) // library marker kkossev.deviceProfileLibV4, line 1552
        // continue processing the descMap report in the old code ... // library marker kkossev.deviceProfileLibV4, line 1553
        logTrace "processClusterAttributeFromDeviceProfile: clusterAttribute ${clusterAttribute} was not found in the attributes list for this deviceProfile ${DEVICE?.description}" // library marker kkossev.deviceProfileLibV4, line 1554
        return false // library marker kkossev.deviceProfileLibV4, line 1555
    } // library marker kkossev.deviceProfileLibV4, line 1556
    value = convertSignedInts(value, foundItem) // library marker kkossev.deviceProfileLibV4, line 1557
    return processFoundItem(descMap, foundItem, value, isSpammyDPsToNotTrace(descMap)) // library marker kkossev.deviceProfileLibV4, line 1558
} // library marker kkossev.deviceProfileLibV4, line 1559

/** // library marker kkossev.deviceProfileLibV4, line 1561
 * Called from standardProcessTuyaDP method in commonLib // library marker kkossev.deviceProfileLibV4, line 1562
 * // library marker kkossev.deviceProfileLibV4, line 1563
 * Processes a Tuya DP (Data Point) received from the device, based on the device profile and its defined Tuya DPs. // library marker kkossev.deviceProfileLibV4, line 1564
 * If a preference exists for the DP, it updates the preference value and sends an event if the DP is declared as an attribute. // library marker kkossev.deviceProfileLibV4, line 1565
 * If no preference exists for the DP, it logs the DP value as an info message. // library marker kkossev.deviceProfileLibV4, line 1566
 * If the DP is spammy (not needed for anything), it does not perform any further processing. // library marker kkossev.deviceProfileLibV4, line 1567
 * // library marker kkossev.deviceProfileLibV4, line 1568
 * @return true if the DP was processed successfully, false otherwise. // library marker kkossev.deviceProfileLibV4, line 1569
 */ // library marker kkossev.deviceProfileLibV4, line 1570
/* groovylint-disable-next-line UnusedMethodParameter */ // library marker kkossev.deviceProfileLibV4, line 1571
public boolean processTuyaDPfromDeviceProfile(final Map descMap, final int dp, final int dp_id, final int fncmd_orig, final int dp_len) { // library marker kkossev.deviceProfileLibV4, line 1572
    logTrace "processTuyaDPfromDeviceProfile: descMap = ${descMap}, dp = ${dp}, dp_id = ${dp_id}, fncmd_orig = ${fncmd_orig}, dp_len = ${dp_len}" // library marker kkossev.deviceProfileLibV4, line 1573
    int fncmd = fncmd_orig // library marker kkossev.deviceProfileLibV4, line 1574
    if (state.deviceProfile == null)  { return false } // library marker kkossev.deviceProfileLibV4, line 1575
    if (isSpammyDPsToIgnore(descMap)) { return true  }       // do not perform any further processing, if this is a spammy report that is not needed for anyhting (such as the LED status) // library marker kkossev.deviceProfileLibV4, line 1576
    if (isInCooldown()) { logDebug "processTuyaDPfromDeviceProfile: in cooldown period, skipping DP processing"; return true }               // do not perform any further processing, if we are in the cooldown period // library marker kkossev.deviceProfileLibV4, line 1577

    if (this.respondsTo('ensureProfilesLoaded')) { ensureProfilesLoaded() } // library marker kkossev.deviceProfileLibV4, line 1579
    Map currentProfile = getCurrentDeviceProfile() // library marker kkossev.deviceProfileLibV4, line 1580
    List<Map> tuyaDPsMap = currentProfile?.tuyaDPs // library marker kkossev.deviceProfileLibV4, line 1581
    if (tuyaDPsMap == null || tuyaDPsMap == [:]) { return false }    // no any Tuya DPs defined in the Device Profile // library marker kkossev.deviceProfileLibV4, line 1582

    Map foundItem = tuyaDPsMap.find { it['dp'] == (dp as int) } // library marker kkossev.deviceProfileLibV4, line 1584
    if (foundItem == null || foundItem == [:]) { // library marker kkossev.deviceProfileLibV4, line 1585
        // DP was not found into the tuyaDPs list for this particular deviceProfile // library marker kkossev.deviceProfileLibV4, line 1586
//      updateStateUnknownDPs(descMap, dp, dp_id, fncmd, dp_len)    // TODO !!!!!!!!!!!!!!!!!!!!!!!!!!!! // library marker kkossev.deviceProfileLibV4, line 1587
        // continue processing the DP report in the old code ... // library marker kkossev.deviceProfileLibV4, line 1588
        return false // library marker kkossev.deviceProfileLibV4, line 1589
    } // library marker kkossev.deviceProfileLibV4, line 1590
    return processFoundItem(descMap, foundItem, fncmd, isSpammyDPsToNotTrace(descMap)) // library marker kkossev.deviceProfileLibV4, line 1591
} // library marker kkossev.deviceProfileLibV4, line 1592

/* // library marker kkossev.deviceProfileLibV4, line 1594
 * deviceProfile DP processor : updates the preference value and calls a custom handler or sends an event if the DP is declared as an attribute in the device profile // library marker kkossev.deviceProfileLibV4, line 1595
 */ // library marker kkossev.deviceProfileLibV4, line 1596
private boolean processFoundItem(final Map descMap, final Map foundItem, int value, boolean doNotTrace = false) { // library marker kkossev.deviceProfileLibV4, line 1597
    if (foundItem == null) { return false } // library marker kkossev.deviceProfileLibV4, line 1598
    // added 10/31/2023 - preProc the attribute value if needed // library marker kkossev.deviceProfileLibV4, line 1599
    if (foundItem.preProc != null) { // library marker kkossev.deviceProfileLibV4, line 1600
        /* groovylint-disable-next-line ParameterReassignment */ // library marker kkossev.deviceProfileLibV4, line 1601
        Integer preProcValue = preProc(foundItem, value) // library marker kkossev.deviceProfileLibV4, line 1602
        if (preProcValue == null) { logDebug "processFoundItem: preProc returned null for ${foundItem.name} value ${value} -> further processing is skipped!" ; return true } // library marker kkossev.deviceProfileLibV4, line 1603
        if (preProcValue != value) { // library marker kkossev.deviceProfileLibV4, line 1604
            logDebug "processFoundItem: <b>preProc</b> changed ${foundItem.name} value to ${preProcValue}" // library marker kkossev.deviceProfileLibV4, line 1605
            /* groovylint-disable-next-line ParameterReassignment */ // library marker kkossev.deviceProfileLibV4, line 1606
            value = preProcValue as int // library marker kkossev.deviceProfileLibV4, line 1607
        } // library marker kkossev.deviceProfileLibV4, line 1608
    } // library marker kkossev.deviceProfileLibV4, line 1609
    //else { logTrace "processFoundItem: no preProc for ${foundItem.name}" } // library marker kkossev.deviceProfileLibV4, line 1610

    String name = foundItem.name                                   // preference name as in the attributes map // library marker kkossev.deviceProfileLibV4, line 1612
    String existingPrefValue = settings[foundItem.name] ?: 'none'  // existing preference value // library marker kkossev.deviceProfileLibV4, line 1613
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1614
    def preferenceValue = null   // preference value // library marker kkossev.deviceProfileLibV4, line 1615
    //log.trace "settings=${settings}" // library marker kkossev.deviceProfileLibV4, line 1616
    boolean preferenceExists = (DEVICE?.preferences != null &&  !DEVICE?.preferences?.isEmpty()) ? DEVICE?.preferences?.containsKey(foundItem.name) : false         // check if there is an existing preference for this clusterAttribute // library marker kkossev.deviceProfileLibV4, line 1617
    //log.trace "preferenceExists=${preferenceExists}" // library marker kkossev.deviceProfileLibV4, line 1618
    boolean isAttribute = device.hasAttribute(foundItem.name)    // check if there is such a attribute for this clusterAttribute // library marker kkossev.deviceProfileLibV4, line 1619
    boolean isEqual = false // library marker kkossev.deviceProfileLibV4, line 1620
    boolean wasChanged = false // library marker kkossev.deviceProfileLibV4, line 1621
    if (!doNotTrace) { logTrace "processFoundItem: name=${foundItem.name}, isAttribute=${isAttribute}, preferenceExists=${preferenceExists}, existingPrefValue=${existingPrefValue} (type ${foundItem.type}, rw=${foundItem.rw}) value is ${value} (description: ${foundItem.description})" } // library marker kkossev.deviceProfileLibV4, line 1622
    // check if the clusterAttribute has the same value as the last one, or the value has changed // library marker kkossev.deviceProfileLibV4, line 1623
    // the previous value may be stored in an attribute, as a preference, as both attribute and preference or not stored anywhere ... // library marker kkossev.deviceProfileLibV4, line 1624
    String unitText     = foundItem.unit != null ? "$foundItem.unit" : '' // library marker kkossev.deviceProfileLibV4, line 1625
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1626
    def valueScaled    // can be number or decimal or string // library marker kkossev.deviceProfileLibV4, line 1627
    String descText = descText  = "${name} is ${value} ${unitText}"    // the default description text for log events // library marker kkossev.deviceProfileLibV4, line 1628

    // TODO - check if clusterAttribute is in the list of the received state.attributes - then we have something to compare ! // library marker kkossev.deviceProfileLibV4, line 1630
    if (!isAttribute && !preferenceExists) {                    // if the previous value of this clusterAttribute is not stored anywhere - just seend an Info log if Debug is enabled // library marker kkossev.deviceProfileLibV4, line 1631
        if (!doNotTrace) {                                      // only if the clusterAttribute is not in the spammy list // library marker kkossev.deviceProfileLibV4, line 1632
            logTrace "processFoundItem: no preference or attribute for ${name} - just log the value, if not equal to the last one..." // library marker kkossev.deviceProfileLibV4, line 1633
            // TODO - scaledValue ????? TODO! // library marker kkossev.deviceProfileLibV4, line 1634
            descText  = "${name} is ${value} ${unitText}" // library marker kkossev.deviceProfileLibV4, line 1635
            if (settings.logEnable) { logInfo "${descText} (Debug logging is enabled)" }  // only when Debug is enabled! // library marker kkossev.deviceProfileLibV4, line 1636
        } // library marker kkossev.deviceProfileLibV4, line 1637
        return true         // no more processing is needed, as this clusterAttribute is NOT a preference and NOT an attribute // library marker kkossev.deviceProfileLibV4, line 1638
    } // library marker kkossev.deviceProfileLibV4, line 1639

    // first, check if there is a preference defined in the deviceProfileV3 to be updated // library marker kkossev.deviceProfileLibV4, line 1641
    if (preferenceExists && !doNotTrace) {  // do not even try to automatically update the preference if it is in the spammy list! - added 04/23/2024 // library marker kkossev.deviceProfileLibV4, line 1642
        // preference exists and its's value is extracted // library marker kkossev.deviceProfileLibV4, line 1643
        (isEqual, preferenceValue)  = compareAndConvertTuyaToHubitatPreferenceValue(foundItem, value, existingPrefValue) // library marker kkossev.deviceProfileLibV4, line 1644
        logTrace "processFoundItem: preference '${name}' exists with existingPrefValue ${existingPrefValue} (type ${foundItem.type}) -> <b>isEqual=${isEqual} preferenceValue=${preferenceValue}</b>" // library marker kkossev.deviceProfileLibV4, line 1645
        if (isEqual == true) {              // the preference is not changed - do nothing // library marker kkossev.deviceProfileLibV4, line 1646
            //log.trace "doNotTrace=${doNotTrace} isSpammyDeviceProfile=${isSpammyDeviceProfile()}" // library marker kkossev.deviceProfileLibV4, line 1647
            if (!(doNotTrace || isSpammyDeviceProfile())) {                                 // the clusterAttribute value is the same as the preference value - no need to update the preference // library marker kkossev.deviceProfileLibV4, line 1648
                logDebug "processFoundItem: no change: preference '${name}' existingPrefValue ${existingPrefValue} equals scaled value ${preferenceValue} (clusterAttribute raw value ${value})" // library marker kkossev.deviceProfileLibV4, line 1649
            } // library marker kkossev.deviceProfileLibV4, line 1650
        } // library marker kkossev.deviceProfileLibV4, line 1651
        else {      // the preferences has changed - update it! // library marker kkossev.deviceProfileLibV4, line 1652
            String scaledPreferenceValue = preferenceValue // library marker kkossev.deviceProfileLibV4, line 1653
            if (foundItem.type == 'enum' && foundItem.scale != null && foundItem.scale != 0 && foundItem.scale != 1) { // library marker kkossev.deviceProfileLibV4, line 1654
                scaledPreferenceValue = ((preferenceValue * safeToInt(foundItem.scale)) as int).toString() // library marker kkossev.deviceProfileLibV4, line 1655
            } // library marker kkossev.deviceProfileLibV4, line 1656
            logDebug "processFoundItem: preference '${name}' value ${existingPrefValue} <b>differs</b> from the new scaled value ${preferenceValue} (clusterAttribute raw value ${value})" // library marker kkossev.deviceProfileLibV4, line 1657
            if (settings.logEnable) { logInfo "updating the preference '${name}' from ${existingPrefValue} to ${preferenceValue} (scaledPreferenceValue=${scaledPreferenceValue}, type=${foundItem.type})" } // library marker kkossev.deviceProfileLibV4, line 1658
            try { // library marker kkossev.deviceProfileLibV4, line 1659
                device.updateSetting("${name}", [value:scaledPreferenceValue, type:foundItem.type]) // library marker kkossev.deviceProfileLibV4, line 1660
                wasChanged = true // library marker kkossev.deviceProfileLibV4, line 1661
            } // library marker kkossev.deviceProfileLibV4, line 1662
            catch (e) { // library marker kkossev.deviceProfileLibV4, line 1663
                logWarn "exception ${e} caught while updating preference ${name} to ${preferenceValue}, type ${foundItem.type}" // library marker kkossev.deviceProfileLibV4, line 1664
            } // library marker kkossev.deviceProfileLibV4, line 1665
        } // library marker kkossev.deviceProfileLibV4, line 1666
    } // library marker kkossev.deviceProfileLibV4, line 1667
    else {    // no preference exists for this clusterAttribute // library marker kkossev.deviceProfileLibV4, line 1668
        // if not in the spammy list - log it! // library marker kkossev.deviceProfileLibV4, line 1669
        unitText = foundItem.unit != null ? "$foundItem.unit" : ''      // TODO - check if unitText must be declared here or outside the if block // library marker kkossev.deviceProfileLibV4, line 1670
        //logInfo "${name} is ${value} ${unitText}" // library marker kkossev.deviceProfileLibV4, line 1671
    } // library marker kkossev.deviceProfileLibV4, line 1672

    // second, send an event if this is declared as an attribute! // library marker kkossev.deviceProfileLibV4, line 1674
    if (isAttribute) {                                         // this clusterAttribute has an attribute that must be sent in an Event // library marker kkossev.deviceProfileLibV4, line 1675
        (isEqual, valueScaled) = compareAndConvertTuyaToHubitatEventValue(foundItem, value, doNotTrace) // library marker kkossev.deviceProfileLibV4, line 1676
        if (isEqual == false) { logTrace "attribute '${name}' exists (type ${foundItem.type}), value ${value} -> <b>isEqual=${isEqual} valueScaled=${valueScaled}</b> wasChanged=${wasChanged}" } // library marker kkossev.deviceProfileLibV4, line 1677
        descText  = "${name} is ${valueScaled} ${unitText}" // library marker kkossev.deviceProfileLibV4, line 1678
        if (settings?.logEnable == true) { descText += " (raw:${value})" } // library marker kkossev.deviceProfileLibV4, line 1679
        if (state.states != null && state.states['isRefresh'] == true) { descText += ' [refresh]' } // library marker kkossev.deviceProfileLibV4, line 1680
        if (isEqual && !wasChanged) {                        // this DP report has the same value as the last one - just send a debug log and move along! // library marker kkossev.deviceProfileLibV4, line 1681
            if (!doNotTrace) { // library marker kkossev.deviceProfileLibV4, line 1682
                if (settings.logEnable) { logDebug "${descText } (no change)" } // library marker kkossev.deviceProfileLibV4, line 1683
            } // library marker kkossev.deviceProfileLibV4, line 1684
            if (foundItem.processDuplicated == true) { // library marker kkossev.deviceProfileLibV4, line 1685
                logDebug 'processDuplicated=true -> continue' // library marker kkossev.deviceProfileLibV4, line 1686
            } // library marker kkossev.deviceProfileLibV4, line 1687

            // patch for inverted motion sensor 2-in-1 // library marker kkossev.deviceProfileLibV4, line 1689
            if (name == 'motion' && is2in1()) {                 // TODO - remove the patch !! // library marker kkossev.deviceProfileLibV4, line 1690
                logDebug 'patch for inverted motion sensor 2-in-1' // library marker kkossev.deviceProfileLibV4, line 1691
            // continue ... // library marker kkossev.deviceProfileLibV4, line 1692
            } // library marker kkossev.deviceProfileLibV4, line 1693

            else { // library marker kkossev.deviceProfileLibV4, line 1695
                if (state.states != null && state.states['isRefresh'] == true) { // library marker kkossev.deviceProfileLibV4, line 1696
                    logTrace 'isRefresh = true - continue and send an event, although there was no change...' // library marker kkossev.deviceProfileLibV4, line 1697
                } // library marker kkossev.deviceProfileLibV4, line 1698
                else { // library marker kkossev.deviceProfileLibV4, line 1699
                    //log.trace "should not be here !!!!!!!!!!" // library marker kkossev.deviceProfileLibV4, line 1700
                    return true       // we are done (if there was potentially a preference, it should be already set to the same value) // library marker kkossev.deviceProfileLibV4, line 1701
                } // library marker kkossev.deviceProfileLibV4, line 1702
            } // library marker kkossev.deviceProfileLibV4, line 1703
        } // library marker kkossev.deviceProfileLibV4, line 1704

        // clusterAttribute value (value) is not equal to the attribute last value or was changed- we must send an update event! // library marker kkossev.deviceProfileLibV4, line 1706
        int divider = safeToInt(foundItem.scale ?: 1) ?: 1 // library marker kkossev.deviceProfileLibV4, line 1707
        float valueCorrected = value / divider // library marker kkossev.deviceProfileLibV4, line 1708
        if (!doNotTrace) { logTrace "value=${value} foundItem.scale=${foundItem.scale}  divider=${divider} valueCorrected=${valueCorrected}" } // library marker kkossev.deviceProfileLibV4, line 1709
        // process the events in the device specific driver.. // library marker kkossev.deviceProfileLibV4, line 1710
        if (this.respondsTo('customProcessDeviceProfileEvent')) { // library marker kkossev.deviceProfileLibV4, line 1711
            customProcessDeviceProfileEvent(descMap, name, valueScaled, unitText, descText)             // used in Zigbee_TRV // library marker kkossev.deviceProfileLibV4, line 1712
        } // library marker kkossev.deviceProfileLibV4, line 1713
        else { // library marker kkossev.deviceProfileLibV4, line 1714
            // no custom handler - send the event as usual // library marker kkossev.deviceProfileLibV4, line 1715
            sendEvent(name : name, value : valueScaled, unit:unitText, descriptionText: descText, type: 'physical', isStateChange: true)    // attribute value is changed - send an event ! // library marker kkossev.deviceProfileLibV4, line 1716
            if (!doNotTrace) { // library marker kkossev.deviceProfileLibV4, line 1717
                logTrace "event ${name} sent w/ valueScaled ${valueScaled}" // library marker kkossev.deviceProfileLibV4, line 1718
                logInfo "${descText}"   // TODO - send info log only if the value has changed?   // TODO - check whether Info log will be sent also for spammy clusterAttribute ? // library marker kkossev.deviceProfileLibV4, line 1719
            } // library marker kkossev.deviceProfileLibV4, line 1720
        } // library marker kkossev.deviceProfileLibV4, line 1721
    } // library marker kkossev.deviceProfileLibV4, line 1722
    return true     // all processing was done here! // library marker kkossev.deviceProfileLibV4, line 1723
} // library marker kkossev.deviceProfileLibV4, line 1724

// not used ? (except for debugging)? TODO // library marker kkossev.deviceProfileLibV4, line 1726
public boolean validateAndFixPreferences(String debugStr) { return validateAndFixPreferences(debugStr.toBoolean() as boolean) } // library marker kkossev.deviceProfileLibV4, line 1727
public boolean validateAndFixPreferences(boolean debug=false) { // library marker kkossev.deviceProfileLibV4, line 1728
    //debug = true // library marker kkossev.deviceProfileLibV4, line 1729
    if (debug) { logTrace "validateAndFixPreferences: preferences=${DEVICE?.preferences}" } // library marker kkossev.deviceProfileLibV4, line 1730
    if (DEVICE?.preferences == null || DEVICE?.preferences == [:]) { logDebug "validateAndFixPreferences: no preferences defined for device profile ${getDeviceProfile()}" ; return false } // library marker kkossev.deviceProfileLibV4, line 1731
    int validationFailures = 0, validationFixes = 0, total = 0 // library marker kkossev.deviceProfileLibV4, line 1732
    /* groovylint-disable-next-line NoDef, VariableTypeRequired */ // library marker kkossev.deviceProfileLibV4, line 1733
    def oldSettingValue, newValue // library marker kkossev.deviceProfileLibV4, line 1734
    String settingType = '' // library marker kkossev.deviceProfileLibV4, line 1735
    DEVICE?.preferences.each { // library marker kkossev.deviceProfileLibV4, line 1736
        Map foundMap = getPreferencesMapByName(it.key) // library marker kkossev.deviceProfileLibV4, line 1737
        if (foundMap == null || foundMap == [:]) { logDebug "validateAndFixPreferences: map not found for preference ${it.key}" ; return false } // library marker kkossev.deviceProfileLibV4, line 1738
        settingType = device.getSettingType(it.key) ; oldSettingValue = device.getSetting(it.key) // library marker kkossev.deviceProfileLibV4, line 1739
        if (settingType == null) { logDebug "validateAndFixPreferences: settingType not found for preference ${it.key}" ; return false } // library marker kkossev.deviceProfileLibV4, line 1740
        if (debug) { logTrace "validateAndFixPreferences: preference ${it.key} (dp=${it.value}) oldSettingValue = ${oldSettingValue} mapType = ${foundMap.type} settingType=${settingType}" } // library marker kkossev.deviceProfileLibV4, line 1741
        if (foundMap.type != settingType) { // library marker kkossev.deviceProfileLibV4, line 1742
            logDebug "validateAndFixPreferences: preference ${it.key} (dp=${it.value}) new mapType = ${foundMap.type} <b>differs</b> from the old settingType=${settingType} (oldSettingValue = ${oldSettingValue}) " // library marker kkossev.deviceProfileLibV4, line 1743
            validationFailures ++ // library marker kkossev.deviceProfileLibV4, line 1744
            // remove the setting and create a new one using the foundMap.type // library marker kkossev.deviceProfileLibV4, line 1745
            try { // library marker kkossev.deviceProfileLibV4, line 1746
                device.removeSetting(it.key) ; logDebug "validateAndFixPreferences: removing setting ${it.key}" // library marker kkossev.deviceProfileLibV4, line 1747
            } catch (e) { // library marker kkossev.deviceProfileLibV4, line 1748
                logWarn "validateAndFixPreferences: exception ${e} caught while removing setting ${it.key}" ; return false // library marker kkossev.deviceProfileLibV4, line 1749
            } // library marker kkossev.deviceProfileLibV4, line 1750
            // first, try to use the old setting value // library marker kkossev.deviceProfileLibV4, line 1751
            try { // library marker kkossev.deviceProfileLibV4, line 1752
                // correct the oldSettingValue type // library marker kkossev.deviceProfileLibV4, line 1753
                if (foundMap.type == 'decimal')     { newValue = oldSettingValue.toDouble() } // library marker kkossev.deviceProfileLibV4, line 1754
                else if (foundMap.type == 'number') { newValue = oldSettingValue.toInteger() } // library marker kkossev.deviceProfileLibV4, line 1755
                else if (foundMap.type == 'bool')   { newValue = oldSettingValue == 'true' ? 1 : 0 } // library marker kkossev.deviceProfileLibV4, line 1756
                else if (foundMap.type == 'enum') { // library marker kkossev.deviceProfileLibV4, line 1757
                    // check if the old settingValue was 'true' or 'false' and convert it to 1 or 0 // library marker kkossev.deviceProfileLibV4, line 1758
                    if (oldSettingValue == 'true' || oldSettingValue == 'false' || oldSettingValue == true || oldSettingValue == false) { // library marker kkossev.deviceProfileLibV4, line 1759
                        newValue = (oldSettingValue == 'true' || oldSettingValue == true) ? '1' : '0' // library marker kkossev.deviceProfileLibV4, line 1760
                    } // library marker kkossev.deviceProfileLibV4, line 1761
                    // check if there are any period chars in the foundMap.map string keys as String and format the settingValue as string with 2 decimals // library marker kkossev.deviceProfileLibV4, line 1762
                    else if (foundMap.map.keySet().toString().any { it.contains('.') }) { // library marker kkossev.deviceProfileLibV4, line 1763
                        newValue = String.format('%.2f', oldSettingValue) // library marker kkossev.deviceProfileLibV4, line 1764
                    } else { // library marker kkossev.deviceProfileLibV4, line 1765
                        // format the settingValue as a string of the integer value // library marker kkossev.deviceProfileLibV4, line 1766
                        newValue = String.format('%d', oldSettingValue) // library marker kkossev.deviceProfileLibV4, line 1767
                    } // library marker kkossev.deviceProfileLibV4, line 1768
                } // library marker kkossev.deviceProfileLibV4, line 1769
                device.updateSetting(it.key, [value:newValue, type:foundMap.type]) // library marker kkossev.deviceProfileLibV4, line 1770
                logDebug "validateAndFixPreferences: removed and updated setting ${it.key} from old type ${settingType} to new type ${foundMap.type} with the old value ${oldSettingValue} to new value ${newValue}" // library marker kkossev.deviceProfileLibV4, line 1771
                validationFixes ++ // library marker kkossev.deviceProfileLibV4, line 1772
            } // library marker kkossev.deviceProfileLibV4, line 1773
            catch (e) { // library marker kkossev.deviceProfileLibV4, line 1774
                logWarn "validateAndFixPreferences: exception '${e}' caught while creating setting ${it.key} with type ${foundMap.type} to new type ${foundMap.type} with the old value ${oldSettingValue} to new value ${newValue}" // library marker kkossev.deviceProfileLibV4, line 1775
                // change the settingValue to the foundMap default value // library marker kkossev.deviceProfileLibV4, line 1776
                try { // library marker kkossev.deviceProfileLibV4, line 1777
                    settingValue = foundMap.defVal // library marker kkossev.deviceProfileLibV4, line 1778
                    device.updateSetting(it.key, [value:settingValue, type:foundMap.type]) // library marker kkossev.deviceProfileLibV4, line 1779
                    logDebug "validateAndFixPreferences: updated setting ${it.key} from old type ${settingType} to new type ${foundMap.type} with <b>default</b> value ${newValue} " // library marker kkossev.deviceProfileLibV4, line 1780
                    validationFixes ++ // library marker kkossev.deviceProfileLibV4, line 1781
                } catch (e2) { // library marker kkossev.deviceProfileLibV4, line 1782
                    logWarn "<b>validateAndFixPreferences: exception '${e2}' caught while setting default value ... Giving up!</b>" ; return false // library marker kkossev.deviceProfileLibV4, line 1783
                } // library marker kkossev.deviceProfileLibV4, line 1784
            } // library marker kkossev.deviceProfileLibV4, line 1785
        } // library marker kkossev.deviceProfileLibV4, line 1786
        total ++ // library marker kkossev.deviceProfileLibV4, line 1787
    } // library marker kkossev.deviceProfileLibV4, line 1788
    logDebug "validateAndFixPreferences: total = ${total} validationFailures = ${validationFailures} validationFixes = ${validationFixes}" // library marker kkossev.deviceProfileLibV4, line 1789
    return true // library marker kkossev.deviceProfileLibV4, line 1790
} // library marker kkossev.deviceProfileLibV4, line 1791

public String fingerprintIt(Map profileMap, Map fingerprint) { // library marker kkossev.deviceProfileLibV4, line 1793
    if (profileMap == null) { return 'profileMap is null' } // library marker kkossev.deviceProfileLibV4, line 1794
    if (fingerprint == null) { return 'fingerprint is null' } // library marker kkossev.deviceProfileLibV4, line 1795
    Map defaultFingerprint = profileMap.defaultFingerprint ?: [:] // library marker kkossev.deviceProfileLibV4, line 1796
    // if there is no defaultFingerprint, use the fingerprint as is // library marker kkossev.deviceProfileLibV4, line 1797
    if (defaultFingerprint == [:]) { // library marker kkossev.deviceProfileLibV4, line 1798
        return fingerprint.toString() // library marker kkossev.deviceProfileLibV4, line 1799
    } // library marker kkossev.deviceProfileLibV4, line 1800
    // for the missing keys, use the default values // library marker kkossev.deviceProfileLibV4, line 1801
    String fingerprintStr = '' // library marker kkossev.deviceProfileLibV4, line 1802
    defaultFingerprint.each { key, value -> // library marker kkossev.deviceProfileLibV4, line 1803
        String keyValue = fingerprint[key] ?: value // library marker kkossev.deviceProfileLibV4, line 1804
        fingerprintStr += "${key}:'${keyValue}', " // library marker kkossev.deviceProfileLibV4, line 1805
    } // library marker kkossev.deviceProfileLibV4, line 1806
    // remove the last comma and space // library marker kkossev.deviceProfileLibV4, line 1807
    fingerprintStr = fingerprintStr[0..-3] // library marker kkossev.deviceProfileLibV4, line 1808
    return fingerprintStr // library marker kkossev.deviceProfileLibV4, line 1809
} // library marker kkossev.deviceProfileLibV4, line 1810

// debug/test method - prints all fingerprints in the g_deviceFingerprintsV4 map // library marker kkossev.deviceProfileLibV4, line 1812
public void printFingerprintsV4() { // library marker kkossev.deviceProfileLibV4, line 1813
    int count = 0 // library marker kkossev.deviceProfileLibV4, line 1814
    String fingerprintsText = "printFingerprintsV4: <br>" // library marker kkossev.deviceProfileLibV4, line 1815

    if (g_deviceFingerprintsV4 != null && !g_deviceFingerprintsV4?.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 1817
        g_deviceFingerprintsV4.each { profileName, profileData -> // library marker kkossev.deviceProfileLibV4, line 1818
            profileData.fingerprints?.each { fingerprint -> // library marker kkossev.deviceProfileLibV4, line 1819
                fingerprintsText += "  ${fingerprint}<br>" // library marker kkossev.deviceProfileLibV4, line 1820
                count++ // library marker kkossev.deviceProfileLibV4, line 1821
            } // library marker kkossev.deviceProfileLibV4, line 1822
        } // library marker kkossev.deviceProfileLibV4, line 1823
    } else { // library marker kkossev.deviceProfileLibV4, line 1824
        fingerprintsText += "<b>No g_deviceFingerprintsV4 available!</b><br>" // library marker kkossev.deviceProfileLibV4, line 1825
    } // library marker kkossev.deviceProfileLibV4, line 1826
    fingerprintsText += "<br><b>Total fingerprints: ${count}</b> size of fingerprintsText=${fingerprintsText.length()}" // library marker kkossev.deviceProfileLibV4, line 1827
    logInfo fingerprintsText // library marker kkossev.deviceProfileLibV4, line 1828
} // library marker kkossev.deviceProfileLibV4, line 1829

public void printPreferences() { // library marker kkossev.deviceProfileLibV4, line 1831
    logDebug "printPreferences: DEVICE?.preferences=${DEVICE?.preferences}" // library marker kkossev.deviceProfileLibV4, line 1832
    if (DEVICE != null && DEVICE?.preferences != null && DEVICE?.preferences != [:] && DEVICE?.device?.isDepricated != true) { // library marker kkossev.deviceProfileLibV4, line 1833
        (DEVICE?.preferences).each { key, value -> // library marker kkossev.deviceProfileLibV4, line 1834
            Map inputMap = inputIt(key, true)   // debug = true // library marker kkossev.deviceProfileLibV4, line 1835
            if (inputMap != null && inputMap != [:]) { // library marker kkossev.deviceProfileLibV4, line 1836
                log.info inputMap // library marker kkossev.deviceProfileLibV4, line 1837
            } // library marker kkossev.deviceProfileLibV4, line 1838
        } // library marker kkossev.deviceProfileLibV4, line 1839
    } // library marker kkossev.deviceProfileLibV4, line 1840
} // library marker kkossev.deviceProfileLibV4, line 1841

void profilesV4info() { // library marker kkossev.deviceProfileLibV4, line 1843
    int size = g_deviceProfilesV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1844
    int fingerprintSize = g_deviceFingerprintsV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1845
    int currentProfileSize = g_currentProfilesV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1846
    List keys = g_deviceProfilesV4 ? new ArrayList(g_deviceProfilesV4.keySet()) : [] // library marker kkossev.deviceProfileLibV4, line 1847
    List fingerprintKeys = g_deviceFingerprintsV4 ? new ArrayList(g_deviceFingerprintsV4.keySet()) : [] // library marker kkossev.deviceProfileLibV4, line 1848
    List currentProfileKeys = g_currentProfilesV4 ? new ArrayList(g_currentProfilesV4.keySet()) : [] // library marker kkossev.deviceProfileLibV4, line 1849

    // Count computed fingerprints // library marker kkossev.deviceProfileLibV4, line 1851
    int totalComputedFingerprints = 0 // library marker kkossev.deviceProfileLibV4, line 1852
    g_deviceFingerprintsV4.each { key, value -> // library marker kkossev.deviceProfileLibV4, line 1853
        totalComputedFingerprints += value.computedFingerprints?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1854
    } // library marker kkossev.deviceProfileLibV4, line 1855

    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 1857
    boolean hasCurrentProfile = g_currentProfilesV4.containsKey(dni) // library marker kkossev.deviceProfileLibV4, line 1858

    // Check for custom profiles // library marker kkossev.deviceProfileLibV4, line 1860
    boolean hasCustomProfiles = (dni && this.hasProperty('g_customProfilesV4') && g_customProfilesV4?.containsKey(dni)) // library marker kkossev.deviceProfileLibV4, line 1861
    int customProfileCount = hasCustomProfiles ? (g_customProfilesV4[dni]?.size() ?: 0) : 0 // library marker kkossev.deviceProfileLibV4, line 1862

    // Get profile source information from state // library marker kkossev.deviceProfileLibV4, line 1864
    String lastJSONSource = state.profilesV4?.get('lastJSONSource') ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 1865
    String customFilename = state.profilesV4?.get('customJSONFilename') // library marker kkossev.deviceProfileLibV4, line 1866
    String customVersion = state.profilesV4?.get('customVersion') // library marker kkossev.deviceProfileLibV4, line 1867
    String customTimestamp = state.profilesV4?.get('customTimestamp') // library marker kkossev.deviceProfileLibV4, line 1868
    String standardVersion = state.profilesV4?.get('version') // library marker kkossev.deviceProfileLibV4, line 1869
    String standardTimestamp = state.profilesV4?.get('timestamp') // library marker kkossev.deviceProfileLibV4, line 1870

    // Determine current source // library marker kkossev.deviceProfileLibV4, line 1872
    String currentSource = hasCustomProfiles ? "CUSTOM" : "STANDARD" // library marker kkossev.deviceProfileLibV4, line 1873

    logInfo "profilesV4info: ========== STANDARD PROFILES ==========" // library marker kkossev.deviceProfileLibV4, line 1875
    logInfo "profilesV4info: g_deviceProfilesV4 size=${size} keys=${keys}" // library marker kkossev.deviceProfileLibV4, line 1876
    if (standardVersion) { // library marker kkossev.deviceProfileLibV4, line 1877
        logInfo "profilesV4info: Standard JSON version=${standardVersion}, timestamp=${standardTimestamp}" // library marker kkossev.deviceProfileLibV4, line 1878
    } // library marker kkossev.deviceProfileLibV4, line 1879
    logInfo "profilesV4info: g_deviceFingerprintsV4 size=${fingerprintSize}" // library marker kkossev.deviceProfileLibV4, line 1880
    logInfo "profilesV4info: total computed fingerprint strings=${totalComputedFingerprints}" // library marker kkossev.deviceProfileLibV4, line 1881

    if (hasCustomProfiles) { // library marker kkossev.deviceProfileLibV4, line 1883
        logInfo "profilesV4info: ========== CUSTOM PROFILES ==========" // library marker kkossev.deviceProfileLibV4, line 1884
        logInfo "profilesV4info: g_customProfilesV4 for device ${dni}: ${customProfileCount} profiles" // library marker kkossev.deviceProfileLibV4, line 1885
        List customKeys = g_customProfilesV4[dni] ? new ArrayList(g_customProfilesV4[dni].keySet()) : [] // library marker kkossev.deviceProfileLibV4, line 1886
        logInfo "profilesV4info: Custom profile keys=${customKeys}" // library marker kkossev.deviceProfileLibV4, line 1887
        if (customFilename) { // library marker kkossev.deviceProfileLibV4, line 1888
            logInfo "profilesV4info: Custom filename='${customFilename}'" // library marker kkossev.deviceProfileLibV4, line 1889
        } // library marker kkossev.deviceProfileLibV4, line 1890
        if (customVersion) { // library marker kkossev.deviceProfileLibV4, line 1891
            logInfo "profilesV4info: Custom version=${customVersion}, timestamp=${customTimestamp}" // library marker kkossev.deviceProfileLibV4, line 1892
        } // library marker kkossev.deviceProfileLibV4, line 1893
    } // library marker kkossev.deviceProfileLibV4, line 1894

    logInfo "profilesV4info: ========== CURRENT DEVICE STATUS ==========" // library marker kkossev.deviceProfileLibV4, line 1896
    logInfo "profilesV4info: Device ${dni} is using <b>${currentSource}</b> profiles" // library marker kkossev.deviceProfileLibV4, line 1897
    logInfo "profilesV4info: Last JSON source: ${lastJSONSource}" // library marker kkossev.deviceProfileLibV4, line 1898
    logInfo "profilesV4info: Current device profile name: ${state.deviceProfile ?: 'UNKNOWN'}" // library marker kkossev.deviceProfileLibV4, line 1899
    logInfo "profilesV4info: g_currentProfilesV4 size=${currentProfileSize} keys=${currentProfileKeys}" // library marker kkossev.deviceProfileLibV4, line 1900

    if (hasCurrentProfile) { // library marker kkossev.deviceProfileLibV4, line 1902
        Map currentProfile = g_currentProfilesV4[dni] // library marker kkossev.deviceProfileLibV4, line 1903
        logInfo "profilesV4info: Current profile for this device (${dni}) has ${currentProfile?.keySet()?.size() ?: 0} sections" // library marker kkossev.deviceProfileLibV4, line 1904
        if (currentProfile != null && !currentProfile.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 1905
            logInfo "profilesV4info: Current profile sections: ${currentProfile?.keySet()}" // library marker kkossev.deviceProfileLibV4, line 1906
            logInfo "profilesV4info: Current profile JSON data: ${JsonOutput.toJson(currentProfile)}" // library marker kkossev.deviceProfileLibV4, line 1907
        } else { // library marker kkossev.deviceProfileLibV4, line 1908
            logWarn "profilesV4info: Current profile is NULL or EMPTY" // library marker kkossev.deviceProfileLibV4, line 1909
        } // library marker kkossev.deviceProfileLibV4, line 1910
    } // library marker kkossev.deviceProfileLibV4, line 1911
    else { // library marker kkossev.deviceProfileLibV4, line 1912
        logWarn "profilesV4info: This device (${dni}) has NO current profile loaded" // library marker kkossev.deviceProfileLibV4, line 1913
    } // library marker kkossev.deviceProfileLibV4, line 1914
} // library marker kkossev.deviceProfileLibV4, line 1915

void clearProfilesCache() { // library marker kkossev.deviceProfileLibV4, line 1917
    g_deviceProfilesV4 = null // library marker kkossev.deviceProfileLibV4, line 1918
    g_deviceFingerprintsV4 = null // library marker kkossev.deviceProfileLibV4, line 1919
    g_currentProfilesV4 = null // library marker kkossev.deviceProfileLibV4, line 1920
    g_profilesLoaded = false // library marker kkossev.deviceProfileLibV4, line 1921
    g_profilesLoading = false // library marker kkossev.deviceProfileLibV4, line 1922
    resetCooldownFlag()    // explicit cache clear always allows an immediate reload // library marker kkossev.deviceProfileLibV4, line 1923

    // Also clear custom profiles for this device if any // library marker kkossev.deviceProfileLibV4, line 1925
    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 1926
    if (dni && this.hasProperty('g_customProfilesV4') && g_customProfilesV4?.containsKey(dni)) { // library marker kkossev.deviceProfileLibV4, line 1927
        g_customProfilesV4.remove(dni) // library marker kkossev.deviceProfileLibV4, line 1928
        logDebug "clearProfilesCache: also cleared custom profiles for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 1929
    } // library marker kkossev.deviceProfileLibV4, line 1930
} // library marker kkossev.deviceProfileLibV4, line 1931

void clearProfilesCacheInfo() { // library marker kkossev.deviceProfileLibV4, line 1933
    int before = g_deviceProfilesV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1934
    int beforeFingerprints = g_deviceFingerprintsV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1935
    int beforeCurrentProfiles = g_currentProfilesV4?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 1936

    // Check for custom profiles before clearing // library marker kkossev.deviceProfileLibV4, line 1938
    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 1939
    boolean hadCustomProfiles = (dni && this.hasProperty('g_customProfilesV4') && g_customProfilesV4?.containsKey(dni)) // library marker kkossev.deviceProfileLibV4, line 1940
    int customProfileCount = hadCustomProfiles ? (g_customProfilesV4[dni]?.size() ?: 0) : 0 // library marker kkossev.deviceProfileLibV4, line 1941

    clearProfilesCache() // library marker kkossev.deviceProfileLibV4, line 1943

    if (hadCustomProfiles) { // library marker kkossev.deviceProfileLibV4, line 1945
        logInfo "clearProfilesCache: cleared ${before} V4 profiles, ${beforeFingerprints} fingerprint entries, ${beforeCurrentProfiles} current profiles, and ${customProfileCount} CUSTOM profiles for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 1946
    } else { // library marker kkossev.deviceProfileLibV4, line 1947
        logInfo "clearProfilesCache: cleared ${before} V4 profiles, ${beforeFingerprints} fingerprint entries, and ${beforeCurrentProfiles} current profiles" // library marker kkossev.deviceProfileLibV4, line 1948
    } // library marker kkossev.deviceProfileLibV4, line 1949
} // library marker kkossev.deviceProfileLibV4, line 1950


/** // library marker kkossev.deviceProfileLibV4, line 1953
 * Reconstructs a complete fingerprint Map by merging original fingerprint with defaultFingerprint values // library marker kkossev.deviceProfileLibV4, line 1954
 * This is similar to fingerprintIt() but returns a Map instead of a formatted String // library marker kkossev.deviceProfileLibV4, line 1955
 */ // library marker kkossev.deviceProfileLibV4, line 1956
private Map reconstructFingerprint(Map profileMap, Map fingerprint) { // library marker kkossev.deviceProfileLibV4, line 1957
    if (profileMap == null || fingerprint == null) {  // library marker kkossev.deviceProfileLibV4, line 1958
        return fingerprint ?: [:]  // library marker kkossev.deviceProfileLibV4, line 1959
    } // library marker kkossev.deviceProfileLibV4, line 1960

    Map defaultFingerprint = profileMap.defaultFingerprint ?: [:] // library marker kkossev.deviceProfileLibV4, line 1962
    // if there is no defaultFingerprint, use the fingerprint as is // library marker kkossev.deviceProfileLibV4, line 1963
    if (defaultFingerprint == [:]) { // library marker kkossev.deviceProfileLibV4, line 1964
        return fingerprint // library marker kkossev.deviceProfileLibV4, line 1965
    } // library marker kkossev.deviceProfileLibV4, line 1966

    // Create a new Map with default values, then overlay with actual fingerprint values // library marker kkossev.deviceProfileLibV4, line 1968
    Map reconstructed = [:] // library marker kkossev.deviceProfileLibV4, line 1969
    defaultFingerprint.each { key, defaultValue -> // library marker kkossev.deviceProfileLibV4, line 1970
        reconstructed[key] = fingerprint[key] ?: defaultValue // library marker kkossev.deviceProfileLibV4, line 1971
    } // library marker kkossev.deviceProfileLibV4, line 1972

    // Add any additional keys that exist in fingerprint but not in defaultFingerprint // library marker kkossev.deviceProfileLibV4, line 1974
    fingerprint.each { key, value -> // library marker kkossev.deviceProfileLibV4, line 1975
        if (!reconstructed.containsKey(key)) { // library marker kkossev.deviceProfileLibV4, line 1976
            reconstructed[key] = value // library marker kkossev.deviceProfileLibV4, line 1977
        } // library marker kkossev.deviceProfileLibV4, line 1978
    } // library marker kkossev.deviceProfileLibV4, line 1979

    return reconstructed // library marker kkossev.deviceProfileLibV4, line 1981
} // library marker kkossev.deviceProfileLibV4, line 1982

@Field static boolean g_OneTimeProfileLoadAttempted = false // library marker kkossev.deviceProfileLibV4, line 1984

boolean loadProfilesFromJSON() { // library marker kkossev.deviceProfileLibV4, line 1986
    if (isInCooldown()) { // library marker kkossev.deviceProfileLibV4, line 1987
        logDebug "loadProfilesFromJSON: in cooldown period, skipping profile load attempt" // library marker kkossev.deviceProfileLibV4, line 1988
        return false // library marker kkossev.deviceProfileLibV4, line 1989
    } // library marker kkossev.deviceProfileLibV4, line 1990
    // Always load the STANDARD profiles file here: g_deviceProfilesV4 is shared JVM-wide by ALL devices // library marker kkossev.deviceProfileLibV4, line 1991
    // using this driver, and this lazy load runs in the context of whichever device happens to need // library marker kkossev.deviceProfileLibV4, line 1992
    // profiles first. Sourcing the filename from that device's per-device state (custom JSON filename) // library marker kkossev.deviceProfileLibV4, line 1993
    // used to poison the shared cache with one device's custom profiles for every other device. // library marker kkossev.deviceProfileLibV4, line 1994
    // Custom profiles are delivered per-device only, via the g_customProfilesV4[dni] overlay // library marker kkossev.deviceProfileLibV4, line 1995
    // (see ensureProfilesLoaded / loadCustomProfilesForDevice). // library marker kkossev.deviceProfileLibV4, line 1996
    String fileName = DEFAULT_PROFILES_FILENAME // library marker kkossev.deviceProfileLibV4, line 1997
    state.profilesV4['lastUsedHeFile'] = fileName // library marker kkossev.deviceProfileLibV4, line 1998
    def data = readFile(fileName) // library marker kkossev.deviceProfileLibV4, line 1999
    if (data == null) { // library marker kkossev.deviceProfileLibV4, line 2000
        logWarn "loadProfilesFromJSON: readFile returned null for ${fileName}" // library marker kkossev.deviceProfileLibV4, line 2001
        String lastError = state.profilesV4['lastReadFileError'] ?: 'unknown error' // library marker kkossev.deviceProfileLibV4, line 2002
        logWarn "loadProfilesFromJSON: lastReadFileError = ${lastError} for ${fileName} g_OneTimeProfileLoadAttempted=${g_OneTimeProfileLoadAttempted}" // library marker kkossev.deviceProfileLibV4, line 2003
        // if the file was not found, and we have not yet attempted to download it from GitHub, do it now // library marker kkossev.deviceProfileLibV4, line 2004
        if ((lastError.contains('Not Found') || lastError.contains('404')) && !g_OneTimeProfileLoadAttempted) { // library marker kkossev.deviceProfileLibV4, line 2005
            sendInfoEvent "loadProfilesFromJSON: file ${fileName} not found - one-time attempt to download from GitHub..." // library marker kkossev.deviceProfileLibV4, line 2006
            g_OneTimeProfileLoadAttempted = true // library marker kkossev.deviceProfileLibV4, line 2007
            clearProfilesCache()   // clear any partially loaded profiles // library marker kkossev.deviceProfileLibV4, line 2008
            runIn(2, 'oneTimeUpdateFromGitHub', [data: [fileName: fileName]]) // library marker kkossev.deviceProfileLibV4, line 2009
        } // library marker kkossev.deviceProfileLibV4, line 2010
        startCooldownTimer() // library marker kkossev.deviceProfileLibV4, line 2011
        return false // library marker kkossev.deviceProfileLibV4, line 2012
    } // library marker kkossev.deviceProfileLibV4, line 2013
    return loadProfilesFromJSONstring(data) // library marker kkossev.deviceProfileLibV4, line 2014
} // library marker kkossev.deviceProfileLibV4, line 2015

void oneTimeUpdateFromGitHub(Map data) { // library marker kkossev.deviceProfileLibV4, line 2017
    String fileName = data?.fileName ?: DEFAULT_PROFILES_FILENAME // library marker kkossev.deviceProfileLibV4, line 2018
    String gitHubUrl = defaultGitHubURL  // Use default URL // library marker kkossev.deviceProfileLibV4, line 2019
    logDebug "oneTimeUpdateFromGitHub: attempting to download ${fileName} and update product profiles from GitHub url ${gitHubUrl}..." // library marker kkossev.deviceProfileLibV4, line 2020
    downloadFromGitHubAndSaveToHE(gitHubUrl) // library marker kkossev.deviceProfileLibV4, line 2021
} // library marker kkossev.deviceProfileLibV4, line 2022


// called froloadProfilesFromJSON // library marker kkossev.deviceProfileLibV4, line 2025
public def readFile(fName) { // library marker kkossev.deviceProfileLibV4, line 2026
    return readFile(fName, true) // library marker kkossev.deviceProfileLibV4, line 2027
} // library marker kkossev.deviceProfileLibV4, line 2028

// allowRetryOnSslError: internal - set false on the retry attempt so we only ever retry once // library marker kkossev.deviceProfileLibV4, line 2030
public def readFile(fName, boolean allowRetryOnSslError) { // library marker kkossev.deviceProfileLibV4, line 2031
    long contentStartTime = now() // library marker kkossev.deviceProfileLibV4, line 2032
    // URL-encode the filename to handle spaces and special characters // library marker kkossev.deviceProfileLibV4, line 2033
    String encodedFileName = URLEncoder.encode(fName, "UTF-8") // library marker kkossev.deviceProfileLibV4, line 2034
    String uri = "http://${location.hub.localIP}:8080/local/${encodedFileName}" // library marker kkossev.deviceProfileLibV4, line 2035

    def params = [ // library marker kkossev.deviceProfileLibV4, line 2037
        uri: uri, // library marker kkossev.deviceProfileLibV4, line 2038
        textParser: true, // library marker kkossev.deviceProfileLibV4, line 2039
        // Inert on a genuine plain-http connection (no TLS handshake, nothing to validate), but PKIX // library marker kkossev.deviceProfileLibV4, line 2040
        // 'unable to find valid certification path' failures have been reported on this call even with // library marker kkossev.deviceProfileLibV4, line 2041
        // hub security disabled - if the request ends up on TLS for any reason, skip cert validation. // library marker kkossev.deviceProfileLibV4, line 2042
        ignoreSSLIssues: true, // library marker kkossev.deviceProfileLibV4, line 2043
        // This call runs while holding the device's singleThreaded semaphore (often from the parse path); // library marker kkossev.deviceProfileLibV4, line 2044
        // without an explicit timeout a hung connection blocks ALL queued methods until the platform's // library marker kkossev.deviceProfileLibV4, line 2045
        // 120s semaphore limit kills them ('Failed to acquire semaphore ... within 120 seconds'). // library marker kkossev.deviceProfileLibV4, line 2046
        timeout: 20, // library marker kkossev.deviceProfileLibV4, line 2047
    ] // library marker kkossev.deviceProfileLibV4, line 2048
    if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2049
    state.profilesV4['lastReadFileError'] = '' // library marker kkossev.deviceProfileLibV4, line 2050
    try { // library marker kkossev.deviceProfileLibV4, line 2051
        httpGet(params) { resp -> // library marker kkossev.deviceProfileLibV4, line 2052
            if(resp!= null) { // library marker kkossev.deviceProfileLibV4, line 2053
                def data = resp.getData(); // library marker kkossev.deviceProfileLibV4, line 2054
                logDebug "readFile: read ${data.length} chars from ${uri}" // library marker kkossev.deviceProfileLibV4, line 2055
                long contentEndTime = now() // library marker kkossev.deviceProfileLibV4, line 2056
                long contentDuration = contentEndTime - contentStartTime // library marker kkossev.deviceProfileLibV4, line 2057
                logDebug "Performance: Content=${contentDuration}ms" // library marker kkossev.deviceProfileLibV4, line 2058
                state.profilesV4['lastReadFileError'] = 'OK' // library marker kkossev.deviceProfileLibV4, line 2059
                return data // library marker kkossev.deviceProfileLibV4, line 2060
            } // library marker kkossev.deviceProfileLibV4, line 2061
            else { // library marker kkossev.deviceProfileLibV4, line 2062
                log.error "${device?.displayName}  Null Response" // library marker kkossev.deviceProfileLibV4, line 2063
                state.profilesV4['lastReadFileError'] = 'null response' // library marker kkossev.deviceProfileLibV4, line 2064
            } // library marker kkossev.deviceProfileLibV4, line 2065
        } // library marker kkossev.deviceProfileLibV4, line 2066
    } catch (exception) { // library marker kkossev.deviceProfileLibV4, line 2067
        String msg = exception.message ?: '' // library marker kkossev.deviceProfileLibV4, line 2068
        // PKIX/certificate-chain errors have been reported on this plain http:// local-storage read // library marker kkossev.deviceProfileLibV4, line 2069
        // (root cause on the hub side not identified yet - seen even with hub security disabled) - // library marker kkossev.deviceProfileLibV4, line 2070
        // retry once after a short delay in case the condition is transient. // library marker kkossev.deviceProfileLibV4, line 2071
        boolean isSslError = msg.contains('PKIX') || msg.contains('SSLHandshake') || msg.contains('certification path') // library marker kkossev.deviceProfileLibV4, line 2072
        if (isSslError && allowRetryOnSslError) { // library marker kkossev.deviceProfileLibV4, line 2073
            logWarn "readFile: SSL/certificate exception reading ${fName} (${msg}) - retrying once after a short delay" // library marker kkossev.deviceProfileLibV4, line 2074
            pauseExecution(1000) // library marker kkossev.deviceProfileLibV4, line 2075
            return readFile(fName, false) // library marker kkossev.deviceProfileLibV4, line 2076
        } // library marker kkossev.deviceProfileLibV4, line 2077
        log.error "${device?.displayName} Connection Exception: ${exception.message} (uri=${uri})" // library marker kkossev.deviceProfileLibV4, line 2078
        state.profilesV4['lastReadFileError'] = exception.message // library marker kkossev.deviceProfileLibV4, line 2079
        return null; // library marker kkossev.deviceProfileLibV4, line 2080
    } // library marker kkossev.deviceProfileLibV4, line 2081
} // library marker kkossev.deviceProfileLibV4, line 2082



boolean loadProfilesFromJSONstring(stringifiedJSON) { // library marker kkossev.deviceProfileLibV4, line 2086
    long startTime = now() // library marker kkossev.deviceProfileLibV4, line 2087

    // idempotent : don't re-parse if already populated // library marker kkossev.deviceProfileLibV4, line 2089
    if (g_deviceProfilesV4 != null && !g_deviceProfilesV4?.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 2090
        logDebug "loadProfilesFromJSON: already loaded (${g_deviceProfilesV4.size()} profiles)" // library marker kkossev.deviceProfileLibV4, line 2091
        return true // library marker kkossev.deviceProfileLibV4, line 2092
    } // library marker kkossev.deviceProfileLibV4, line 2093
    try { // library marker kkossev.deviceProfileLibV4, line 2094
        logDebug "loadProfilesFromJSON: start loading device profiles from JSON..." // library marker kkossev.deviceProfileLibV4, line 2095
        if (!stringifiedJSON) { // library marker kkossev.deviceProfileLibV4, line 2096
            logWarn "loadProfilesFromJSON: stringifiedJSON is empty/null" // library marker kkossev.deviceProfileLibV4, line 2097
            return false // library marker kkossev.deviceProfileLibV4, line 2098
        } // library marker kkossev.deviceProfileLibV4, line 2099

        def jsonSlurper = new JsonSlurper(); // library marker kkossev.deviceProfileLibV4, line 2101
        def parsed = jsonSlurper.parseText("${stringifiedJSON}"); // library marker kkossev.deviceProfileLibV4, line 2102

        def dp = parsed?.deviceProfiles // library marker kkossev.deviceProfileLibV4, line 2104
        if (!(dp instanceof Map) || dp.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 2105
            logWarn "loadProfilesFromJSON: parsed deviceProfiles missing or empty" // library marker kkossev.deviceProfileLibV4, line 2106
            startCooldownTimer() // library marker kkossev.deviceProfileLibV4, line 2107
            return false // library marker kkossev.deviceProfileLibV4, line 2108
        } // library marker kkossev.deviceProfileLibV4, line 2109
        resetCooldownFlag() // library marker kkossev.deviceProfileLibV4, line 2110

        // Extract version and timestamp metadata // library marker kkossev.deviceProfileLibV4, line 2112
        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2113
        state.profilesV4['version'] = parsed?.version ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2114
        state.profilesV4['timestamp'] = parsed?.timestamp ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2115
        logDebug "loadProfilesFromJSON: JSON version=${state.profilesV4['version']}, timestamp=${state.profilesV4['timestamp']}" // library marker kkossev.deviceProfileLibV4, line 2116

        // !!!!!!!!!!!!!!!!!!!!!!! // library marker kkossev.deviceProfileLibV4, line 2118
        // Populate g_deviceProfilesV4 // library marker kkossev.deviceProfileLibV4, line 2119
        if (g_deviceProfilesV4 == null) { g_deviceProfilesV4 = [:] }   // initialize if null // library marker kkossev.deviceProfileLibV4, line 2120
        else { g_deviceProfilesV4.clear() }                             // clear existing entries if any // library marker kkossev.deviceProfileLibV4, line 2121
        g_deviceProfilesV4.putAll(dp as Map) // library marker kkossev.deviceProfileLibV4, line 2122
        logDebug "loadProfilesFromJSON: g_deviceProfilesV4 populated with ${g_deviceProfilesV4.size()} profiles" // library marker kkossev.deviceProfileLibV4, line 2123

        // Populate g_deviceFingerprintsV4 using bulk assignment for better performance // library marker kkossev.deviceProfileLibV4, line 2125
        // Use fingerprintIt() logic to reconstruct complete fingerprint data // library marker kkossev.deviceProfileLibV4, line 2126
        Map localFingerprints = [:] // library marker kkossev.deviceProfileLibV4, line 2127

        g_deviceProfilesV4.each { profileKey, profileMap -> // library marker kkossev.deviceProfileLibV4, line 2129
            // Reconstruct complete fingerprint Maps and pre-compute strings // library marker kkossev.deviceProfileLibV4, line 2130
            List<Map> reconstructedFingerprints = [] // library marker kkossev.deviceProfileLibV4, line 2131
            List<String> computedFingerprintStrings = [] // library marker kkossev.deviceProfileLibV4, line 2132

            if (profileMap.fingerprints != null) { // library marker kkossev.deviceProfileLibV4, line 2134
                profileMap.fingerprints.each { fingerprint -> // library marker kkossev.deviceProfileLibV4, line 2135
                    // Reconstruct complete fingerprint using fingerprintIt logic // library marker kkossev.deviceProfileLibV4, line 2136
                    Map reconstructedFingerprint = reconstructFingerprint(profileMap, fingerprint) // library marker kkossev.deviceProfileLibV4, line 2137
                    reconstructedFingerprints.add(reconstructedFingerprint) // library marker kkossev.deviceProfileLibV4, line 2138

                    // Also create formatted string for debugging // library marker kkossev.deviceProfileLibV4, line 2140
                    String fpString = fingerprintIt(profileMap, fingerprint) // library marker kkossev.deviceProfileLibV4, line 2141
                    if (fpString && fpString != 'profileMap is null' && fpString != 'fingerprint is null') { // library marker kkossev.deviceProfileLibV4, line 2142
                        computedFingerprintStrings.add(fpString) // library marker kkossev.deviceProfileLibV4, line 2143
                    } // library marker kkossev.deviceProfileLibV4, line 2144
                } // library marker kkossev.deviceProfileLibV4, line 2145
            } // library marker kkossev.deviceProfileLibV4, line 2146

            localFingerprints[profileKey] = [ // library marker kkossev.deviceProfileLibV4, line 2148
                description: profileMap.description ?: '', // library marker kkossev.deviceProfileLibV4, line 2149
                fingerprints: reconstructedFingerprints, // Use reconstructed complete fingerprints // library marker kkossev.deviceProfileLibV4, line 2150
                computedFingerprints: computedFingerprintStrings // library marker kkossev.deviceProfileLibV4, line 2151
            ] // library marker kkossev.deviceProfileLibV4, line 2152
        } // library marker kkossev.deviceProfileLibV4, line 2153
        if (g_deviceFingerprintsV4 == null) { g_deviceFingerprintsV4 = [:] }   // initialize if null // library marker kkossev.deviceProfileLibV4, line 2154
        else { g_deviceFingerprintsV4.clear() }                             // clear existing entries if any // library marker kkossev.deviceProfileLibV4, line 2155
        g_deviceFingerprintsV4.putAll(localFingerprints) // library marker kkossev.deviceProfileLibV4, line 2156
        logDebug "loadProfilesFromJSON: g_deviceFingerprintsV4 populated with ${g_deviceFingerprintsV4.size()} entries" // library marker kkossev.deviceProfileLibV4, line 2157

        // Count total computed fingerprint strings // library marker kkossev.deviceProfileLibV4, line 2159
        int totalComputedFingerprints = 0 // library marker kkossev.deviceProfileLibV4, line 2160
        localFingerprints.each { key, value -> // library marker kkossev.deviceProfileLibV4, line 2161
            totalComputedFingerprints += value.computedFingerprints?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 2162
        } // library marker kkossev.deviceProfileLibV4, line 2163

        // NOTE: g_profilesLoaded flag is managed by ensureProfilesLoaded(), not here // library marker kkossev.deviceProfileLibV4, line 2165
        // This keeps loadProfilesFromJSON() as a pure function // library marker kkossev.deviceProfileLibV4, line 2166
        long endTime = now() // library marker kkossev.deviceProfileLibV4, line 2167
        long executionTime = endTime - startTime // library marker kkossev.deviceProfileLibV4, line 2168

        logDebug "loadProfilesFromJSON: loaded ${g_deviceProfilesV4.size()} profiles: ${g_deviceProfilesV4.keySet()}" // library marker kkossev.deviceProfileLibV4, line 2170
        logDebug "loadProfilesFromJSON: populated ${g_deviceFingerprintsV4.size()} fingerprint entries" // library marker kkossev.deviceProfileLibV4, line 2171
        logDebug "loadProfilesFromJSON: pre-computed ${totalComputedFingerprints} fingerprint strings" // library marker kkossev.deviceProfileLibV4, line 2172
        logDebug "loadProfilesFromJSON: execution time: ${executionTime}ms" // library marker kkossev.deviceProfileLibV4, line 2173
        return true // library marker kkossev.deviceProfileLibV4, line 2174

    } catch (Exception e) { // library marker kkossev.deviceProfileLibV4, line 2176
        long endTime = now() // library marker kkossev.deviceProfileLibV4, line 2177
        long executionTime = endTime - startTime // library marker kkossev.deviceProfileLibV4, line 2178
        logError "loadProfilesFromJSON exception: error converting JSON: ${e.message} (execution time: ${executionTime}ms)" // library marker kkossev.deviceProfileLibV4, line 2179
        startCooldownTimer() // library marker kkossev.deviceProfileLibV4, line 2180
        return false // library marker kkossev.deviceProfileLibV4, line 2181
    } // library marker kkossev.deviceProfileLibV4, line 2182
} // library marker kkossev.deviceProfileLibV4, line 2183


void startCooldownTimer() { // library marker kkossev.deviceProfileLibV4, line 2186
    if (isInCooldown()) { // library marker kkossev.deviceProfileLibV4, line 2187
        return // library marker kkossev.deviceProfileLibV4, line 2188
    } // library marker kkossev.deviceProfileLibV4, line 2189
    g_loadProfilesCooldownUntil = now() + LOAD_PROFILES_COOLDOWN_MS // library marker kkossev.deviceProfileLibV4, line 2190
    runInMillis(LOAD_PROFILES_COOLDOWN_MS, resetCooldownFlag, [overwrite: true]) // library marker kkossev.deviceProfileLibV4, line 2191
    logWarn "startCooldownTimer: starting cooldown timer for ${LOAD_PROFILES_COOLDOWN_MS} ms to prevent multiple profile loading attempts" // library marker kkossev.deviceProfileLibV4, line 2192
} // library marker kkossev.deviceProfileLibV4, line 2193

void resetCooldownFlag() { // library marker kkossev.deviceProfileLibV4, line 2195
    g_loadProfilesCooldownUntil = 0L // library marker kkossev.deviceProfileLibV4, line 2196
    logDebug "resetCooldownFlag: cooldown period ended, can attempt profile loading again" // library marker kkossev.deviceProfileLibV4, line 2197
} // library marker kkossev.deviceProfileLibV4, line 2198

boolean isInCooldown() { // library marker kkossev.deviceProfileLibV4, line 2200
    return now() < g_loadProfilesCooldownUntil // library marker kkossev.deviceProfileLibV4, line 2201
} // library marker kkossev.deviceProfileLibV4, line 2202



/** // library marker kkossev.deviceProfileLibV4, line 2206
 * Ensures that device profiles are loaded with thread-safe lazy loading // library marker kkossev.deviceProfileLibV4, line 2207
 * This is the main function that should be called before accessing g_deviceProfilesV4 // library marker kkossev.deviceProfileLibV4, line 2208
 * @return true if profiles are loaded successfully, false otherwise // library marker kkossev.deviceProfileLibV4, line 2209
 */ // library marker kkossev.deviceProfileLibV4, line 2210
private boolean ensureProfilesLoaded() { // library marker kkossev.deviceProfileLibV4, line 2211
    // Fast path: already loaded // library marker kkossev.deviceProfileLibV4, line 2212
//    if (!g_deviceProfilesV4.isEmpty() && g_profilesLoaded) { // library marker kkossev.deviceProfileLibV4, line 2213
    if (g_profilesLoaded && !g_currentProfilesV4?.isEmpty()) {       // !!!!!!!!!!!!!!!!!!!!!!!! TODO - check !!!!!!!!!!!!!!!!!!!!!!!!!! // library marker kkossev.deviceProfileLibV4, line 2214
        return true // library marker kkossev.deviceProfileLibV4, line 2215
    } // library marker kkossev.deviceProfileLibV4, line 2216
    if (state.profilesV4 == null) { state.profilesV4 = [:] }   // initialize state variable if not present // library marker kkossev.deviceProfileLibV4, line 2217
    if (isInCooldown()) { // library marker kkossev.deviceProfileLibV4, line 2218
        state.profilesV4['cooldownSkipsCtr'] = (state.profilesV4['cooldownSkipsCtr'] ?: 0) + 1 // library marker kkossev.deviceProfileLibV4, line 2219
        logDebug "ensureProfilesLoaded: in cooldown period, skipping profile load attempt" // library marker kkossev.deviceProfileLibV4, line 2220
        return false // library marker kkossev.deviceProfileLibV4, line 2221
    } // library marker kkossev.deviceProfileLibV4, line 2222
    // Check if another thread is already loading // library marker kkossev.deviceProfileLibV4, line 2223
    if (g_profilesLoading) { // library marker kkossev.deviceProfileLibV4, line 2224
        // Wait briefly for other thread to finish // library marker kkossev.deviceProfileLibV4, line 2225
        for (int i = 0; i < 10; i++) { // library marker kkossev.deviceProfileLibV4, line 2226
            state.profilesV4['waitForOtherThreadCtr'] = (state.profilesV4['waitForOtherThreadCtr'] ?: 0) + 1 // library marker kkossev.deviceProfileLibV4, line 2227
            logInfo "ensureProfilesLoaded: waiting <b>100ms</b> for other thread to finish loading... try ${i+1}/10" // library marker kkossev.deviceProfileLibV4, line 2228
            pauseExecution(100) // library marker kkossev.deviceProfileLibV4, line 2229
            if (g_profilesLoaded && !g_deviceProfilesV4?.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 2230
                sendInfoEvent "ensureProfilesLoaded: other thread finished loading" // library marker kkossev.deviceProfileLibV4, line 2231
                return true // library marker kkossev.deviceProfileLibV4, line 2232
            } // library marker kkossev.deviceProfileLibV4, line 2233
        } // library marker kkossev.deviceProfileLibV4, line 2234
        // If still loading after wait, return false - don't interfere with other thread // library marker kkossev.deviceProfileLibV4, line 2235
        sendInfoEvent "ensureProfilesLoaded: timeout waiting for other thread, giving up!" // library marker kkossev.deviceProfileLibV4, line 2236
        state.profilesV4['waitForOtherThreadTimeouts'] = (state.profilesV4['waitForOtherThreadTimeouts'] ?: 0) + 1 // library marker kkossev.deviceProfileLibV4, line 2237
        return false // library marker kkossev.deviceProfileLibV4, line 2238
    } // library marker kkossev.deviceProfileLibV4, line 2239

    // Acquire loading lock // library marker kkossev.deviceProfileLibV4, line 2241
    g_profilesLoading = true // library marker kkossev.deviceProfileLibV4, line 2242
    try { // library marker kkossev.deviceProfileLibV4, line 2243
        // Double-check after acquiring lock // library marker kkossev.deviceProfileLibV4, line 2244
        Boolean isEmpty = (g_deviceProfilesV4 == null) ? true : g_deviceProfilesV4?.isEmpty() // library marker kkossev.deviceProfileLibV4, line 2245
        if (isEmpty || !g_profilesLoaded) { // library marker kkossev.deviceProfileLibV4, line 2246
            state.profilesV4['loadProfilesCtr'] = (state.profilesV4['loadProfilesCtr'] ?: 0) + 1 // library marker kkossev.deviceProfileLibV4, line 2247
            logDebug "ensureProfilesLoaded: loading device profiles...(isEmpty=${isEmpty}, g_profilesLoaded=${g_profilesLoaded})" // library marker kkossev.deviceProfileLibV4, line 2248
            boolean result = loadProfilesFromJSON() // library marker kkossev.deviceProfileLibV4, line 2249
            if (result) { // library marker kkossev.deviceProfileLibV4, line 2250
                g_profilesLoaded = true // library marker kkossev.deviceProfileLibV4, line 2251
                String version = state.profilesV4?.version ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2252
                String timestamp = state.profilesV4?.timestamp ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2253
                sendInfoEvent "Successfully loaded ${g_deviceProfilesV4.size()} deviceProfilesV4 profiles (version: ${version}, timestamp: ${timestamp})  ⚠️ Refresh this page to see updated profiles in the dropdown!" // library marker kkossev.deviceProfileLibV4, line 2254
            } else { // library marker kkossev.deviceProfileLibV4, line 2255
                sendInfoEvent "ensureProfilesLoaded: failed to load device profiles (loadProfilesFromJSON() failed)" // library marker kkossev.deviceProfileLibV4, line 2256
                startCooldownTimer() // library marker kkossev.deviceProfileLibV4, line 2257
            } // library marker kkossev.deviceProfileLibV4, line 2258
            g_profilesLoading = false // library marker kkossev.deviceProfileLibV4, line 2259

            // State-based persistence: Check if we should auto-load custom profiles // library marker kkossev.deviceProfileLibV4, line 2261
            String lastSource = state.profilesV4?.get('lastJSONSource') // library marker kkossev.deviceProfileLibV4, line 2262
            String customFilename = state.profilesV4?.get('customJSONFilename') // library marker kkossev.deviceProfileLibV4, line 2263
            String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 2264

            if (result && lastSource == 'custom' && customFilename != null && dni) { // library marker kkossev.deviceProfileLibV4, line 2266
                logDebug "ensureProfilesLoaded: lastJSONSource is 'custom', attempting to load ${customFilename} for device ${dni}" // library marker kkossev.deviceProfileLibV4, line 2267
                boolean customResult = loadCustomProfilesForDevice(dni, customFilename) // library marker kkossev.deviceProfileLibV4, line 2268
                if (!customResult) { // library marker kkossev.deviceProfileLibV4, line 2269
                    logWarn "ensureProfilesLoaded: failed to auto-load custom profiles from '${customFilename}', device will use standard profiles" // library marker kkossev.deviceProfileLibV4, line 2270
                    // Don't fail - standard profiles are still loaded and valid // library marker kkossev.deviceProfileLibV4, line 2271
                } // library marker kkossev.deviceProfileLibV4, line 2272
            } else if (result && lastSource == 'standard') { // library marker kkossev.deviceProfileLibV4, line 2273
                logDebug "ensureProfilesLoaded: lastJSONSource is 'standard', using standard profiles" // library marker kkossev.deviceProfileLibV4, line 2274
            } // library marker kkossev.deviceProfileLibV4, line 2275

            return result  // Return true if standard profiles loaded, even if custom failed // library marker kkossev.deviceProfileLibV4, line 2277
        } // library marker kkossev.deviceProfileLibV4, line 2278

        return true // library marker kkossev.deviceProfileLibV4, line 2280
    } finally { // library marker kkossev.deviceProfileLibV4, line 2281
        g_profilesLoading = false // library marker kkossev.deviceProfileLibV4, line 2282
    } // library marker kkossev.deviceProfileLibV4, line 2283
} // library marker kkossev.deviceProfileLibV4, line 2284

/** // library marker kkossev.deviceProfileLibV4, line 2286
 * Downloads and loads STANDARD device profiles from GitHub // library marker kkossev.deviceProfileLibV4, line 2287
 * Saves to local storage and remembers this choice after reboot // library marker kkossev.deviceProfileLibV4, line 2288
 */ // library marker kkossev.deviceProfileLibV4, line 2289
void loadStandardProfilesFromGitHub() { // library marker kkossev.deviceProfileLibV4, line 2290
    logInfo "loadStandardProfilesFromGitHub: downloading and loading STANDARD profiles from GitHub" // library marker kkossev.deviceProfileLibV4, line 2291

    // Download from GitHub and save to local storage // library marker kkossev.deviceProfileLibV4, line 2293
    downloadFromGitHubAndSaveToHE(defaultGitHubURL) // library marker kkossev.deviceProfileLibV4, line 2294

    // downloadFromGitHubAndSaveToHE() already loads the profiles directly from the downloaded content when // library marker kkossev.deviceProfileLibV4, line 2296
    // it succeeds - only fall back to re-reading them from local storage if that direct load didn't happen // library marker kkossev.deviceProfileLibV4, line 2297
    // (e.g. the download itself failed). // library marker kkossev.deviceProfileLibV4, line 2298
    boolean result = g_profilesLoaded && !g_deviceProfilesV4?.isEmpty() // library marker kkossev.deviceProfileLibV4, line 2299
    if (!result) { // library marker kkossev.deviceProfileLibV4, line 2300
        clearProfilesCache() // library marker kkossev.deviceProfileLibV4, line 2301
        result = ensureProfilesLoaded() // library marker kkossev.deviceProfileLibV4, line 2302
    } // library marker kkossev.deviceProfileLibV4, line 2303

    if (result) { // library marker kkossev.deviceProfileLibV4, line 2305
        // Remember this choice - user explicitly chose standard profiles // library marker kkossev.deviceProfileLibV4, line 2306
        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2307
        state.profilesV4['lastJSONSource'] = 'standard' // library marker kkossev.deviceProfileLibV4, line 2308
        state.profilesV4.remove('customJSONFilename')  // Clear custom filename // library marker kkossev.deviceProfileLibV4, line 2309
        state.profilesV4.remove('customFilename')       // Remove legacy key from older versions // library marker kkossev.deviceProfileLibV4, line 2310

        // Clear any custom profiles for this device // library marker kkossev.deviceProfileLibV4, line 2312
        String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 2313
        if (dni && g_customProfilesV4?.containsKey(dni)) { // library marker kkossev.deviceProfileLibV4, line 2314
            g_customProfilesV4.remove(dni) // library marker kkossev.deviceProfileLibV4, line 2315
            clearCustomJSONAttribute() // library marker kkossev.deviceProfileLibV4, line 2316
        } // library marker kkossev.deviceProfileLibV4, line 2317

        // Retry profile detection if this device was previously stuck at UNKNOWN - the newly (re)loaded // library marker kkossev.deviceProfileLibV4, line 2319
        // profiles may now contain a matching fingerprint that wasn't available on the last attempt // library marker kkossev.deviceProfileLibV4, line 2320
        if (shouldDetectDeviceProfile()) { setDeviceNameAndProfile() } // library marker kkossev.deviceProfileLibV4, line 2321
        ensureCurrentProfileLoaded() // library marker kkossev.deviceProfileLibV4, line 2322

        // Update deviceProfileFile attribute to show currently loaded file // library marker kkossev.deviceProfileLibV4, line 2324
        sendEvent(name: 'deviceProfileFile', value: DEFAULT_PROFILES_FILENAME, type: 'digital') // library marker kkossev.deviceProfileLibV4, line 2325

        String version = state.profilesV4?.version ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2327
        String timestamp = state.profilesV4?.timestamp ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2328
        logInfo "✅ Successfully loaded STANDARD profiles from GitHub (version: ${version}, timestamp: ${timestamp})" // library marker kkossev.deviceProfileLibV4, line 2329
        sendInfoEvent "Standard profiles loaded from GitHub. Press F5 to refresh the page." // library marker kkossev.deviceProfileLibV4, line 2330
    } else { // library marker kkossev.deviceProfileLibV4, line 2331
        sendInfoEvent "❌ Failed to download standard profiles from GitHub" // library marker kkossev.deviceProfileLibV4, line 2332
    } // library marker kkossev.deviceProfileLibV4, line 2333
} // library marker kkossev.deviceProfileLibV4, line 2334

// Backward compatibility - redirect old command to new one // library marker kkossev.deviceProfileLibV4, line 2336
void updateFromGitHub() { // library marker kkossev.deviceProfileLibV4, line 2337
    logDebug "updateFromGitHub: redirecting to loadStandardProfilesFromGitHub()" // library marker kkossev.deviceProfileLibV4, line 2338
    loadStandardProfilesFromGitHub() // library marker kkossev.deviceProfileLibV4, line 2339
} // library marker kkossev.deviceProfileLibV4, line 2340

/** // library marker kkossev.deviceProfileLibV4, line 2342
 * Reloads STANDARD device profiles from Hubitat local storage // library marker kkossev.deviceProfileLibV4, line 2343
 * Use after manual edits to the local standard JSON file // library marker kkossev.deviceProfileLibV4, line 2344
 * Remembers this choice after reboot // library marker kkossev.deviceProfileLibV4, line 2345
 */ // library marker kkossev.deviceProfileLibV4, line 2346
void loadStandardProfilesFromLocalStorage() { // library marker kkossev.deviceProfileLibV4, line 2347
    logInfo "loadStandardProfilesFromLocalStorage: reloading STANDARD device profiles from Hubitat local storage (${DEFAULT_PROFILES_FILENAME})" // library marker kkossev.deviceProfileLibV4, line 2348

    // Clear all cached profiles // library marker kkossev.deviceProfileLibV4, line 2350
    clearProfilesCache() // library marker kkossev.deviceProfileLibV4, line 2351

    // Load standard profiles from local storage // library marker kkossev.deviceProfileLibV4, line 2353
    boolean result = ensureProfilesLoaded() // library marker kkossev.deviceProfileLibV4, line 2354

    if (result) { // library marker kkossev.deviceProfileLibV4, line 2356
        // Remember this choice - user explicitly chose standard profiles // library marker kkossev.deviceProfileLibV4, line 2357
        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2358
        state.profilesV4['lastJSONSource'] = 'standard' // library marker kkossev.deviceProfileLibV4, line 2359
        state.profilesV4.remove('customJSONFilename')  // Clear custom filename // library marker kkossev.deviceProfileLibV4, line 2360
        state.profilesV4.remove('customFilename')       // Remove legacy key from older versions // library marker kkossev.deviceProfileLibV4, line 2361

        // Clear any custom profiles for this device // library marker kkossev.deviceProfileLibV4, line 2363
        String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 2364
        if (dni && g_customProfilesV4?.containsKey(dni)) { // library marker kkossev.deviceProfileLibV4, line 2365
            g_customProfilesV4.remove(dni) // library marker kkossev.deviceProfileLibV4, line 2366
            clearCustomJSONAttribute() // library marker kkossev.deviceProfileLibV4, line 2367
        } // library marker kkossev.deviceProfileLibV4, line 2368

        // Retry profile detection if this device was previously stuck at UNKNOWN - the newly (re)loaded // library marker kkossev.deviceProfileLibV4, line 2370
        // profiles may now contain a matching fingerprint that wasn't available on the last attempt // library marker kkossev.deviceProfileLibV4, line 2371
        if (shouldDetectDeviceProfile()) { setDeviceNameAndProfile() } // library marker kkossev.deviceProfileLibV4, line 2372
        ensureCurrentProfileLoaded() // library marker kkossev.deviceProfileLibV4, line 2373

        // Update deviceProfileFile attribute to show currently loaded file // library marker kkossev.deviceProfileLibV4, line 2375
        sendEvent(name: 'deviceProfileFile', value: DEFAULT_PROFILES_FILENAME, type: 'digital') // library marker kkossev.deviceProfileLibV4, line 2376

        String version = state.profilesV4?.version ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2378
        String timestamp = state.profilesV4?.timestamp ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2379
        logInfo "✅ Successfully loaded STANDARD profiles (version: ${version}, timestamp: ${timestamp})" // library marker kkossev.deviceProfileLibV4, line 2380
        sendInfoEvent "Standard profiles loaded from ${DEFAULT_PROFILES_FILENAME}. Press F5 to refresh the page." // library marker kkossev.deviceProfileLibV4, line 2381
    } else { // library marker kkossev.deviceProfileLibV4, line 2382
        sendInfoEvent "❌ Failed to reload standard device profiles from local storage" // library marker kkossev.deviceProfileLibV4, line 2383
    } // library marker kkossev.deviceProfileLibV4, line 2384
} // library marker kkossev.deviceProfileLibV4, line 2385

// Backward compatibility - redirect old command to new one // library marker kkossev.deviceProfileLibV4, line 2387
void updateFromLocalStorage() { // library marker kkossev.deviceProfileLibV4, line 2388
    logDebug "updateFromLocalStorage: redirecting to loadStandardProfilesFromLocalStorage()" // library marker kkossev.deviceProfileLibV4, line 2389
    loadStandardProfilesFromLocalStorage() // library marker kkossev.deviceProfileLibV4, line 2390
} // library marker kkossev.deviceProfileLibV4, line 2391

// Backward compatibility alias // library marker kkossev.deviceProfileLibV4, line 2393
void loadStandardProfiles() { // library marker kkossev.deviceProfileLibV4, line 2394
    logDebug "loadStandardProfiles: redirecting to loadStandardProfilesFromLocalStorage()" // library marker kkossev.deviceProfileLibV4, line 2395
    loadStandardProfilesFromLocalStorage() // library marker kkossev.deviceProfileLibV4, line 2396
} // library marker kkossev.deviceProfileLibV4, line 2397

/** // library marker kkossev.deviceProfileLibV4, line 2399
 * Loads CUSTOM device profiles from a specific JSON file on Hubitat local storage // library marker kkossev.deviceProfileLibV4, line 2400
 * Remembers this choice after reboot via state persistence // library marker kkossev.deviceProfileLibV4, line 2401
 * @param filename Custom JSON filename (e.g., "deviceProfilesV4_custom.json") // library marker kkossev.deviceProfileLibV4, line 2402
 */ // library marker kkossev.deviceProfileLibV4, line 2403
void loadUserCustomProfilesFromLocalStorage(String filename) { // library marker kkossev.deviceProfileLibV4, line 2404
    String trimmedFilename = filename?.trim() ?: "" // library marker kkossev.deviceProfileLibV4, line 2405

    // If filename is empty, check the deviceProfileFile attribute // library marker kkossev.deviceProfileLibV4, line 2407
    if (trimmedFilename.isEmpty()) { // library marker kkossev.deviceProfileLibV4, line 2408
        String attrValue = device.currentValue('deviceProfileFile') // library marker kkossev.deviceProfileLibV4, line 2409
        if (attrValue != null && !attrValue.isEmpty() && attrValue != DEFAULT_PROFILES_FILENAME) { // library marker kkossev.deviceProfileLibV4, line 2410
            logInfo "loadUserCustomProfilesFromLocalStorage: using deviceProfileFile attribute value: ${attrValue}" // library marker kkossev.deviceProfileLibV4, line 2411
            trimmedFilename = attrValue // library marker kkossev.deviceProfileLibV4, line 2412
        } else { // library marker kkossev.deviceProfileLibV4, line 2413
            logWarn "loadUserCustomProfilesFromLocalStorage: filename parameter is required and deviceProfileFile attribute is empty or default" // library marker kkossev.deviceProfileLibV4, line 2414
            sendInfoEvent "❌ Custom JSON filename is required" // library marker kkossev.deviceProfileLibV4, line 2415
            return // library marker kkossev.deviceProfileLibV4, line 2416
        } // library marker kkossev.deviceProfileLibV4, line 2417
    } // library marker kkossev.deviceProfileLibV4, line 2418
    logInfo "loadUserCustomProfilesFromLocalStorage: loading CUSTOM device profiles from ${trimmedFilename}" // library marker kkossev.deviceProfileLibV4, line 2419

    // Clear all cached profiles first // library marker kkossev.deviceProfileLibV4, line 2421
    clearProfilesCache() // library marker kkossev.deviceProfileLibV4, line 2422

    // First ensure standard profiles are loaded (needed for fallback) // library marker kkossev.deviceProfileLibV4, line 2424
    boolean standardResult = ensureProfilesLoaded() // library marker kkossev.deviceProfileLibV4, line 2425

    if (!standardResult) { // library marker kkossev.deviceProfileLibV4, line 2427
        sendInfoEvent "❌ Failed to load standard profiles - cannot proceed with custom profiles" // library marker kkossev.deviceProfileLibV4, line 2428
        return // library marker kkossev.deviceProfileLibV4, line 2429
    } // library marker kkossev.deviceProfileLibV4, line 2430

    // Load custom profiles for this device // library marker kkossev.deviceProfileLibV4, line 2432
    String dni = device?.deviceNetworkId // library marker kkossev.deviceProfileLibV4, line 2433
    if (!dni) { // library marker kkossev.deviceProfileLibV4, line 2434
        logWarn "loadCustomProfiles: device DNI is null" // library marker kkossev.deviceProfileLibV4, line 2435
        sendInfoEvent "❌ Device DNI is null - cannot load custom profiles" // library marker kkossev.deviceProfileLibV4, line 2436
        return // library marker kkossev.deviceProfileLibV4, line 2437
    } // library marker kkossev.deviceProfileLibV4, line 2438

    boolean customResult = loadCustomProfilesForDevice(dni, trimmedFilename) // library marker kkossev.deviceProfileLibV4, line 2440

    if (customResult) { // library marker kkossev.deviceProfileLibV4, line 2442
        // Remember this choice - user explicitly chose custom profiles // library marker kkossev.deviceProfileLibV4, line 2443
        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2444
        state.profilesV4['lastJSONSource'] = 'custom' // library marker kkossev.deviceProfileLibV4, line 2445
        state.profilesV4['customJSONFilename'] = trimmedFilename // library marker kkossev.deviceProfileLibV4, line 2446

        // Retry profile detection if this device was previously stuck at UNKNOWN - the newly loaded // library marker kkossev.deviceProfileLibV4, line 2448
        // custom profile may now contain a matching fingerprint that wasn't available on the last attempt // library marker kkossev.deviceProfileLibV4, line 2449
        if (shouldDetectDeviceProfile()) { setDeviceNameAndProfile() } // library marker kkossev.deviceProfileLibV4, line 2450

        // Reload current profile with custom data // library marker kkossev.deviceProfileLibV4, line 2452
        ensureCurrentProfileLoaded() // library marker kkossev.deviceProfileLibV4, line 2453

        // Update deviceProfileFile attribute to show currently loaded custom file // library marker kkossev.deviceProfileLibV4, line 2455
        sendEvent(name: 'deviceProfileFile', value: trimmedFilename, type: 'digital') // library marker kkossev.deviceProfileLibV4, line 2456

        String version = state.profilesV4?.customVersion ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2458
        String timestamp = state.profilesV4?.customTimestamp ?: 'unknown' // library marker kkossev.deviceProfileLibV4, line 2459
        int count = state.profilesV4?.customProfileCount ?: 0 // library marker kkossev.deviceProfileLibV4, line 2460
        logInfo "✅ Successfully loaded CUSTOM profiles from ${trimmedFilename} (version: ${version}, timestamp: ${timestamp}, profiles: ${count})" // library marker kkossev.deviceProfileLibV4, line 2461
        sendInfoEvent "Custom profiles loaded from ${trimmedFilename}. Press F5 to refresh the page." // library marker kkossev.deviceProfileLibV4, line 2462
    } else { // library marker kkossev.deviceProfileLibV4, line 2463
        sendInfoEvent "❌ Failed to load custom profiles from ${trimmedFilename}" // library marker kkossev.deviceProfileLibV4, line 2464
    } // library marker kkossev.deviceProfileLibV4, line 2465
} // library marker kkossev.deviceProfileLibV4, line 2466



// updateFromGitHub command - download JSON profiles from GitHub and store to Hubitat local storage // library marker kkossev.deviceProfileLibV4, line 2470
void downloadFromGitHubAndSaveToHE(String url) { // library marker kkossev.deviceProfileLibV4, line 2471
    if (state.gitHubV4 == null) { state.gitHubV4 = [:] }    // (BUGS.md B11) the httpGet response closure writes into it - an NPE there is swallowed by the outer catch and the download is silently discarded // library marker kkossev.deviceProfileLibV4, line 2472
    long startTime = now() // library marker kkossev.deviceProfileLibV4, line 2473
    String gitHubUrl = url // library marker kkossev.deviceProfileLibV4, line 2474
    String fileName = DEFAULT_PROFILES_FILENAME // library marker kkossev.deviceProfileLibV4, line 2475

    // If URL is provided, try to extract filename from it // library marker kkossev.deviceProfileLibV4, line 2477
    if (url?.trim()) { // library marker kkossev.deviceProfileLibV4, line 2478
        try { // library marker kkossev.deviceProfileLibV4, line 2479
            String urlPath = gitHubUrl.split('/').last() // library marker kkossev.deviceProfileLibV4, line 2480
            if (urlPath.toLowerCase().endsWith('.json')) { // library marker kkossev.deviceProfileLibV4, line 2481
                fileName = urlPath // library marker kkossev.deviceProfileLibV4, line 2482
            } // library marker kkossev.deviceProfileLibV4, line 2483
        } catch (Exception e) { } // library marker kkossev.deviceProfileLibV4, line 2484
    } // library marker kkossev.deviceProfileLibV4, line 2485
    logInfo "updateFromGitHub: downloading ${fileName} from ${gitHubUrl}" // library marker kkossev.deviceProfileLibV4, line 2486
    try { // library marker kkossev.deviceProfileLibV4, line 2487
        // Download JSON content from GitHub // library marker kkossev.deviceProfileLibV4, line 2488
        long downloadStartTime = now() // library marker kkossev.deviceProfileLibV4, line 2489
        def params = [ // library marker kkossev.deviceProfileLibV4, line 2490
            uri: gitHubUrl, // library marker kkossev.deviceProfileLibV4, line 2491
            //textParser: true  // This is the key! Same as working readFile method // library marker kkossev.deviceProfileLibV4, line 2492
            // Bounded timeout: this download can run while holding the device's singleThreaded semaphore; // library marker kkossev.deviceProfileLibV4, line 2493
            // a hub without internet access would otherwise hang here until the platform's 120s semaphore // library marker kkossev.deviceProfileLibV4, line 2494
            // limit kills every queued method on this device. // library marker kkossev.deviceProfileLibV4, line 2495
            timeout: 30, // library marker kkossev.deviceProfileLibV4, line 2496
        ] // library marker kkossev.deviceProfileLibV4, line 2497

        // Hubitat 2.1.8+: ignore SSL cert/hostname validation issues for HTTPS profile downloads. // library marker kkossev.deviceProfileLibV4, line 2499
        if ((gitHubUrl ?: '').toLowerCase().startsWith('https://')) { // library marker kkossev.deviceProfileLibV4, line 2500
            params.ignoreSSLIssues = true // library marker kkossev.deviceProfileLibV4, line 2501
            logDebug "downloadFromGitHubAndSaveToHE: using ignoreSSLIssues=true for HTTPS profile download" // library marker kkossev.deviceProfileLibV4, line 2502
        } // library marker kkossev.deviceProfileLibV4, line 2503

        logDebug "updateFromGitHub: HTTP params: ${params}" // library marker kkossev.deviceProfileLibV4, line 2505

        httpGet(params) { resp -> // library marker kkossev.deviceProfileLibV4, line 2507
            logDebug "updateFromGitHub: Response status: ${resp?.status}" // library marker kkossev.deviceProfileLibV4, line 2508
            state.gitHubV4['httpGetCallsCtr'] = (state.gitHubV4['httpGetCallsCtr'] ?: 0) + 1 // library marker kkossev.deviceProfileLibV4, line 2509
            state.gitHubV4['httpGetLastStatus'] = resp?.status // library marker kkossev.deviceProfileLibV4, line 2510

            if (resp?.status == 200 && resp?.data) { // library marker kkossev.deviceProfileLibV4, line 2512
                // Fix StringReader issue - get actual text content without explicit class references // library marker kkossev.deviceProfileLibV4, line 2513
                String jsonContent = "" // library marker kkossev.deviceProfileLibV4, line 2514
                def responseData = resp.getData() // library marker kkossev.deviceProfileLibV4, line 2515

                if (responseData instanceof String) { // library marker kkossev.deviceProfileLibV4, line 2517
                    jsonContent = responseData // library marker kkossev.deviceProfileLibV4, line 2518
                } else if (responseData?.hasProperty('text')) { // library marker kkossev.deviceProfileLibV4, line 2519
                    // Handle StringReader without explicit class reference // library marker kkossev.deviceProfileLibV4, line 2520
                    jsonContent = responseData.text // library marker kkossev.deviceProfileLibV4, line 2521
                } else { // library marker kkossev.deviceProfileLibV4, line 2522
                    jsonContent = responseData.toString() // library marker kkossev.deviceProfileLibV4, line 2523
                } // library marker kkossev.deviceProfileLibV4, line 2524

                long downloadEndTime = now() // library marker kkossev.deviceProfileLibV4, line 2526
                long downloadDuration = downloadEndTime - downloadStartTime // library marker kkossev.deviceProfileLibV4, line 2527
                //logInfo "updateFromGitHub: downloaded ${jsonContent.length()} characters" // library marker kkossev.deviceProfileLibV4, line 2528
                //logDebug "updateFromGitHub: first 100 chars: ${jsonContent.take(100)}" // library marker kkossev.deviceProfileLibV4, line 2529
                //logInfo "updateFromGitHub: Performance - Download: ${downloadDuration}ms" // library marker kkossev.deviceProfileLibV4, line 2530
                sendInfoEvent "Successfully downloaded ${fileName} from GitHub, ${jsonContent.length()} characters in ${downloadDuration}ms" // library marker kkossev.deviceProfileLibV4, line 2531
                state.gitHubV4['lastDownloadSize'] = jsonContent.length() // library marker kkossev.deviceProfileLibV4, line 2532
                state.gitHubV4['lastDownloadTime'] = now() // library marker kkossev.deviceProfileLibV4, line 2533
                state.gitHubV4['lastDownloadDuration'] = downloadDuration // library marker kkossev.deviceProfileLibV4, line 2534

                // Validate it's actually JSON content // library marker kkossev.deviceProfileLibV4, line 2536
                if (jsonContent.length() < 100 || !jsonContent.trim().startsWith("{")) { // library marker kkossev.deviceProfileLibV4, line 2537
                    //logWarn "updateFromGitHub: ❌ Downloaded content doesn't appear to be valid JSON" // library marker kkossev.deviceProfileLibV4, line 2538
                    logWarn "updateFromGitHub: Content preview: ${jsonContent.take(200)}" // library marker kkossev.deviceProfileLibV4, line 2539
                    state.gitHubV4['lastDownloadError'] = "Invalid JSON" // library marker kkossev.deviceProfileLibV4, line 2540
                    sendInfoEvent "updateFromGitHub: ❌ Downloaded content doesn't appear to be valid JSON" // library marker kkossev.deviceProfileLibV4, line 2541
                    return // library marker kkossev.deviceProfileLibV4, line 2542
                } // library marker kkossev.deviceProfileLibV4, line 2543
                state.gitHubV4['lastDownloadError'] = null // library marker kkossev.deviceProfileLibV4, line 2544

                // Parse and extract version/timestamp information for debugging // library marker kkossev.deviceProfileLibV4, line 2546
                try { // library marker kkossev.deviceProfileLibV4, line 2547
                    def jsonSlurper = new groovy.json.JsonSlurper() // library marker kkossev.deviceProfileLibV4, line 2548
                    def parsedJson = jsonSlurper.parseText(jsonContent) // library marker kkossev.deviceProfileLibV4, line 2549

                    def version = parsedJson?.version ?: "unknown" // library marker kkossev.deviceProfileLibV4, line 2551
                    def timestamp = parsedJson?.timestamp ?: "unknown" // library marker kkossev.deviceProfileLibV4, line 2552
                    def author = parsedJson?.author ?: "unknown" // library marker kkossev.deviceProfileLibV4, line 2553
                    def profileCount = parsedJson?.deviceProfiles?.size() ?: 0 // library marker kkossev.deviceProfileLibV4, line 2554

                    logDebug "updateFromGitHub: JSON Metadata - Version: ${version}, Timestamp: ${timestamp}" // library marker kkossev.deviceProfileLibV4, line 2556
                    logDebug "updateFromGitHub: JSON Metadata - Author: ${author}, Device Profiles: ${profileCount}" // library marker kkossev.deviceProfileLibV4, line 2557
                    state.gitHubV4['lastDownloadVersion'] = version // library marker kkossev.deviceProfileLibV4, line 2558
                    state.gitHubV4['lastDownloadTimestamp'] = timestamp // library marker kkossev.deviceProfileLibV4, line 2559

                } catch (Exception jsonException) { // library marker kkossev.deviceProfileLibV4, line 2561
                    logWarn "updateFromGitHub: Could not parse JSON metadata: ${jsonException.message}" // library marker kkossev.deviceProfileLibV4, line 2562
                    state.gitHubV4['lastDownloadVersion'] = null // library marker kkossev.deviceProfileLibV4, line 2563
                    state.gitHubV4['lastDownloadTimestamp'] = null // library marker kkossev.deviceProfileLibV4, line 2564
                    sendInfoEvent "updateFromGitHub: ❌ Could not parse JSON metadata: ${jsonException.message}" // library marker kkossev.deviceProfileLibV4, line 2565
                    return // library marker kkossev.deviceProfileLibV4, line 2566
                } // library marker kkossev.deviceProfileLibV4, line 2567

                // Store the content to Hubitat local storage using uploadHubFile // library marker kkossev.deviceProfileLibV4, line 2569
                try { // library marker kkossev.deviceProfileLibV4, line 2570
                    long uploadStartTime = now() // library marker kkossev.deviceProfileLibV4, line 2571
                    // Use uploadHubFile to save content directly to local storage (correct API method) // library marker kkossev.deviceProfileLibV4, line 2572
                    def fileBytes = jsonContent.getBytes("UTF-8") // library marker kkossev.deviceProfileLibV4, line 2573
                    uploadHubFile(fileName, fileBytes)  // void method - no return value // library marker kkossev.deviceProfileLibV4, line 2574

                    long uploadEndTime = now() // library marker kkossev.deviceProfileLibV4, line 2576
                    long uploadDuration = uploadEndTime - uploadStartTime // library marker kkossev.deviceProfileLibV4, line 2577

                    sendInfoEvent "updateFromGitHub: Successfully uploaded ${fileName} to Hubitat local storage, ${uploadDuration}ms, ${fileBytes.length} bytes" // library marker kkossev.deviceProfileLibV4, line 2579
                    //logInfo "updateFromGitHub: File size: ${jsonContent.length()} characters" // library marker kkossev.deviceProfileLibV4, line 2580
                    //logInfo "updateFromGitHub: Performance - Upload: ${uploadDuration}ms" // library marker kkossev.deviceProfileLibV4, line 2581
                    //sendInfoEvent "Successfully updated ${fileName} (${jsonContent.length()} characters) in Hubitat local storage" // library marker kkossev.deviceProfileLibV4, line 2582

                    // Load the profiles directly from the content already in memory instead of reading the // library marker kkossev.deviceProfileLibV4, line 2584
                    // file back from local storage over the network right after this HTTPS call - readFile() // library marker kkossev.deviceProfileLibV4, line 2585
                    // uses a plain http:// httpGet, but chaining it immediately after an ignoreSSLIssues:true // library marker kkossev.deviceProfileLibV4, line 2586
                    // HTTPS request has been observed to fail with PKIX certificate errors on some hubs. // library marker kkossev.deviceProfileLibV4, line 2587
                    clearProfilesCache() // library marker kkossev.deviceProfileLibV4, line 2588
                    if (loadProfilesFromJSONstring(jsonContent)) { // library marker kkossev.deviceProfileLibV4, line 2589
                        g_profilesLoaded = true // library marker kkossev.deviceProfileLibV4, line 2590
                        if (state.profilesV4 == null) { state.profilesV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2591
                        state.profilesV4['lastUsedHeFile'] = fileName // library marker kkossev.deviceProfileLibV4, line 2592
                    } else { // library marker kkossev.deviceProfileLibV4, line 2593
                        logWarn "updateFromGitHub: loadProfilesFromJSONstring() failed on the downloaded content" // library marker kkossev.deviceProfileLibV4, line 2594
                    } // library marker kkossev.deviceProfileLibV4, line 2595

                    long endTime = now() // library marker kkossev.deviceProfileLibV4, line 2597
                    long totalDuration = endTime - startTime // library marker kkossev.deviceProfileLibV4, line 2598
                    logInfo "updateFromGitHub: Performance - Total: ${totalDuration}ms" // library marker kkossev.deviceProfileLibV4, line 2599
                } catch (Exception fileException) { // library marker kkossev.deviceProfileLibV4, line 2600
                    logWarn "updateFromGitHub: ❌ Error saving file: ${fileException.message}" // library marker kkossev.deviceProfileLibV4, line 2601
                    logDebug "updateFromGitHub: File save exception: ${fileException}" // library marker kkossev.deviceProfileLibV4, line 2602
                    sendInfoEvent "Error saving file: ${fileException.message}" // library marker kkossev.deviceProfileLibV4, line 2603
                    state.gitHubV4['lastDownloadError'] = "File save error" // library marker kkossev.deviceProfileLibV4, line 2604
                } // library marker kkossev.deviceProfileLibV4, line 2605
            } else { // library marker kkossev.deviceProfileLibV4, line 2606
                logWarn "updateFromGitHub: ❌ Failed to download from GitHub. HTTP status: ${resp?.status}" // library marker kkossev.deviceProfileLibV4, line 2607
                state.gitHubV4['lastDownloadError'] = "HTTP status ${resp?.status}" // library marker kkossev.deviceProfileLibV4, line 2608
                sendInfoEvent "Failed to download from GitHub. HTTP status: ${resp?.status}" // library marker kkossev.deviceProfileLibV4, line 2609
            } // library marker kkossev.deviceProfileLibV4, line 2610
        } // library marker kkossev.deviceProfileLibV4, line 2611

    } catch (Exception e) { // library marker kkossev.deviceProfileLibV4, line 2613
        if (state.gitHubV4 == null) { state.gitHubV4 = [:] } // library marker kkossev.deviceProfileLibV4, line 2614
        state.gitHubV4['catchedExceptionsCtr'] = (state.gitHubV4['catchedExceptionsCtr'] ?: 0) + 1 // library marker kkossev.deviceProfileLibV4, line 2615
        state.gitHubV4['lastException'] = e.message // library marker kkossev.deviceProfileLibV4, line 2616
        state.gitHubV4['lastExceptionTime'] = now() // library marker kkossev.deviceProfileLibV4, line 2617
        logWarn "updateFromGitHub: ❌ Error: ${e.message}" // library marker kkossev.deviceProfileLibV4, line 2618
        logDebug "updateFromGitHub: Full exception: ${e}" // library marker kkossev.deviceProfileLibV4, line 2619
        sendInfoEvent "updateFromGitHub: ❌ Error: ${e.message}" // library marker kkossev.deviceProfileLibV4, line 2620
    } // library marker kkossev.deviceProfileLibV4, line 2621
} // library marker kkossev.deviceProfileLibV4, line 2622

// ~~~~~ end include (197) kkossev.deviceProfileLibV4 ~~~~~

// ~~~~~ start include (180) kkossev.motionLib ~~~~~
/* groovylint-disable CompileStatic, CouldBeSwitchStatement, DuplicateListLiteral, DuplicateNumberLiteral, DuplicateStringLiteral, ImplicitClosureParameter, ImplicitReturnStatement, Instanceof, LineLength, MethodCount, MethodSize, NoDouble, NoFloat, NoWildcardImports, ParameterCount, ParameterName, UnnecessaryElseStatement, UnnecessaryGetter, UnnecessaryPublicModifier, UnnecessarySetter, UnusedImport */ // library marker kkossev.motionLib, line 1
library( // library marker kkossev.motionLib, line 2
    base: 'driver', author: 'Krassimir Kossev', category: 'zigbee', description: 'Zigbee Motion Library', name: 'motionLib', namespace: 'kkossev', // library marker kkossev.motionLib, line 3
    importUrl: 'https://raw.githubusercontent.com/kkossev/Hubitat/refs/heads/development/Libraries/motionLib.groovy', documentationLink: 'https://github.com/kkossev/Hubitat/wiki/libraries-motionLib', // library marker kkossev.motionLib, line 4
    version: '3.2.3' // library marker kkossev.motionLib, line 5
) // library marker kkossev.motionLib, line 6
/*  Zigbee Motion Library // library marker kkossev.motionLib, line 7
 * // library marker kkossev.motionLib, line 8
 *  Licensed Virtual the Apache License, Version 2.0 // library marker kkossev.motionLib, line 9
 * // library marker kkossev.motionLib, line 10
 * ver. 3.2.0  2024-07-06 kkossev  - added motionLib.groovy; added [digital] [physical] to the descriptionText // library marker kkossev.motionLib, line 11
 * ver. 3.2.1  2025-03-24 kkossev  - documentation // library marker kkossev.motionLib, line 12
 * ver. 3.2.2  2025-10-12 kkossev  - setMotion help text improved // library marker kkossev.motionLib, line 13
 * ver. 3.2.3  2026-08-05 kkossev  - (dev.branch) motionResetTimer description warns that the value must be longer than the device Keep Time; motionReset recommendation text now says for which sensors 'false' is the right value; bug fix: the Motion Reset Timer input visibility check used '.value' on a Boolean setting; setMotion() icon changed to the walking figure // library marker kkossev.motionLib, line 14
 * // library marker kkossev.motionLib, line 15
 *                                   TODO: // library marker kkossev.motionLib, line 16
*/ // library marker kkossev.motionLib, line 17

static String motionLibVersion()   { '3.2.3' } // library marker kkossev.motionLib, line 19
static String motionLibStamp() { '2026/08/05 10:50 PM' } // library marker kkossev.motionLib, line 20

metadata { // library marker kkossev.motionLib, line 22
    capability 'MotionSensor' // library marker kkossev.motionLib, line 23
    // no custom attributes // library marker kkossev.motionLib, line 24
    command 'setMotion', [[name: 'setMotion', type: 'ENUM', constraints: ['No selection', 'active', 'inactive'], description: '🚶 Force motion state to active or inactive for testing purposes']]    // keep our own 'No selection' first - it is the only harmless value the user can explicitly pick; setMotion() has no no-arg overload, so an un-selected Run has nothing safe to dispatch to // library marker kkossev.motionLib, line 25
    preferences { // library marker kkossev.motionLib, line 26
        if (device) { // library marker kkossev.motionLib, line 27
            if (('motionReset' in DEVICE?.preferences) && (DEVICE?.preferences.motionReset == true)) { // library marker kkossev.motionLib, line 28
                input(name: 'motionReset', type: 'bool', title: '<b>Reset Motion to Inactive</b>', description: 'Software Reset Motion to Inactive after timeout. Recommended value is <b>false</b> for sensors that report motion inactive on their own', defaultValue: false) // library marker kkossev.motionLib, line 29
                if (settings?.motionReset == true) {     // must match the guard in handleMotion() - '.value' on a Boolean is not valid Groovy and would hide this input while the software reset kept running // library marker kkossev.motionLib, line 30
                    input('motionResetTimer', 'number', title: '<b>Motion Reset Timer</b>', description: 'After motion is detected, wait ___ second(s) until resetting to inactive state. Default = 60 seconds. Set this <b>longer</b> than the device Keep Time, otherwise the motion is reset while the sensor still considers it active.', range: '0..7200', defaultValue: 60) // library marker kkossev.motionLib, line 31
                } // library marker kkossev.motionLib, line 32
            } // library marker kkossev.motionLib, line 33
            if (advancedOptions == true) { // library marker kkossev.motionLib, line 34
                if ('invertMotion' in DEVICE?.preferences) { // library marker kkossev.motionLib, line 35
                    input(name: 'invertMotion', type: 'bool', title: '<b>Invert Motion Active/Not Active</b>', description: 'Some Tuya motion sensors may report the motion active/inactive inverted...', defaultValue: false) // library marker kkossev.motionLib, line 36
                } // library marker kkossev.motionLib, line 37
            } // library marker kkossev.motionLib, line 38
        } // library marker kkossev.motionLib, line 39
    } // library marker kkossev.motionLib, line 40
} // library marker kkossev.motionLib, line 41

public void handleMotion(final boolean motionActive, final boolean isDigital=false) { // library marker kkossev.motionLib, line 43
    boolean motionActiveCopy = motionActive // library marker kkossev.motionLib, line 44

    if (settings.invertMotion == true) {    // patch!! fix it! // library marker kkossev.motionLib, line 46
        motionActiveCopy = !motionActiveCopy // library marker kkossev.motionLib, line 47
    } // library marker kkossev.motionLib, line 48

    //log.trace "handleMotion: motionActive=${motionActiveCopy}, isDigital=${isDigital}" // library marker kkossev.motionLib, line 50
    if (motionActiveCopy) { // library marker kkossev.motionLib, line 51
        int timeout = settings?.motionResetTimer ?: 0 // library marker kkossev.motionLib, line 52
        // If the sensor only sends a motion detected message, the reset to motion inactive must be  performed in code // library marker kkossev.motionLib, line 53
        if (settings?.motionReset == true && timeout != 0) { // library marker kkossev.motionLib, line 54
            runIn(timeout, 'resetToMotionInactive', [overwrite: true]) // library marker kkossev.motionLib, line 55
        } // library marker kkossev.motionLib, line 56
        if (device.currentState('motion')?.value != 'active') { // library marker kkossev.motionLib, line 57
            state.motionStarted = unix2formattedDate(now()) // library marker kkossev.motionLib, line 58
        } // library marker kkossev.motionLib, line 59
    } // library marker kkossev.motionLib, line 60
    else { // library marker kkossev.motionLib, line 61
        if (device.currentState('motion')?.value == 'inactive') { // library marker kkossev.motionLib, line 62
            logDebug "ignored motion inactive event after ${getSecondsInactive()}s" // library marker kkossev.motionLib, line 63
            return      // do not process a second motion inactive event! // library marker kkossev.motionLib, line 64
        } // library marker kkossev.motionLib, line 65
    } // library marker kkossev.motionLib, line 66
    sendMotionEvent(motionActiveCopy, isDigital) // library marker kkossev.motionLib, line 67
} // library marker kkossev.motionLib, line 68

public void sendMotionEvent(final boolean motionActive, boolean isDigital=false) { // library marker kkossev.motionLib, line 70
    String descriptionText = 'Detected motion' // library marker kkossev.motionLib, line 71
    if (motionActive) { // library marker kkossev.motionLib, line 72
        descriptionText = device.currentValue('motion') == 'active' ? "Motion is active ${getSecondsInactive()}s" : 'Detected motion' // library marker kkossev.motionLib, line 73
    } // library marker kkossev.motionLib, line 74
    else { // library marker kkossev.motionLib, line 75
        descriptionText = "Motion reset to inactive after ${getSecondsInactive()}s" // library marker kkossev.motionLib, line 76
    } // library marker kkossev.motionLib, line 77
    if (isDigital) { descriptionText += ' [digital]' } // library marker kkossev.motionLib, line 78
    logInfo "${descriptionText}" // library marker kkossev.motionLib, line 79
    sendEvent( // library marker kkossev.motionLib, line 80
            name            : 'motion', // library marker kkossev.motionLib, line 81
            value            : motionActive ? 'active' : 'inactive', // library marker kkossev.motionLib, line 82
            type            : isDigital == true ? 'digital' : 'physical', // library marker kkossev.motionLib, line 83
            descriptionText : descriptionText // library marker kkossev.motionLib, line 84
    ) // library marker kkossev.motionLib, line 85
    //runIn(1, formatAttrib, [overwrite: true]) // library marker kkossev.motionLib, line 86
} // library marker kkossev.motionLib, line 87

public void resetToMotionInactive() { // library marker kkossev.motionLib, line 89
    if (device.currentState('motion')?.value == 'active') { // library marker kkossev.motionLib, line 90
        String descText = "Motion reset to inactive after ${getSecondsInactive()}s (software timeout)" // library marker kkossev.motionLib, line 91
        sendEvent( // library marker kkossev.motionLib, line 92
            name : 'motion', // library marker kkossev.motionLib, line 93
            value : 'inactive', // library marker kkossev.motionLib, line 94
            isStateChange : true, // library marker kkossev.motionLib, line 95
            type:  'digital', // library marker kkossev.motionLib, line 96
            descriptionText : descText // library marker kkossev.motionLib, line 97
        ) // library marker kkossev.motionLib, line 98
        logInfo "${descText}" // library marker kkossev.motionLib, line 99
    } // library marker kkossev.motionLib, line 100
    else { // library marker kkossev.motionLib, line 101
        logDebug "ignored resetToMotionInactive (software timeout) after ${getSecondsInactive()}s" // library marker kkossev.motionLib, line 102
    } // library marker kkossev.motionLib, line 103
} // library marker kkossev.motionLib, line 104

public void setMotion(String mode) { // library marker kkossev.motionLib, line 106
    if (mode == 'active') { // library marker kkossev.motionLib, line 107
        handleMotion(motionActive = true, isDigital = true) // library marker kkossev.motionLib, line 108
    } else if (mode == 'inactive') { // library marker kkossev.motionLib, line 109
        handleMotion(motionActive = false, isDigital = true) // library marker kkossev.motionLib, line 110
    } else { // library marker kkossev.motionLib, line 111
        if (settings?.txtEnable) { // library marker kkossev.motionLib, line 112
            log.warn "${device.displayName} please select motion action" // library marker kkossev.motionLib, line 113
        } // library marker kkossev.motionLib, line 114
    } // library marker kkossev.motionLib, line 115
} // library marker kkossev.motionLib, line 116

public int getSecondsInactive() { // library marker kkossev.motionLib, line 118
    Long unixTime = 0 // library marker kkossev.motionLib, line 119
    try { unixTime = formattedDate2unix(state.motionStarted) } catch (Exception e) { logWarn "getSecondsInactive: ${e}" } // library marker kkossev.motionLib, line 120
    if (unixTime) { return Math.round((now() - unixTime) / 1000) as int } // library marker kkossev.motionLib, line 121
    return settings?.motionResetTimer ?: 0 // library marker kkossev.motionLib, line 122
} // library marker kkossev.motionLib, line 123

public List<String> refreshAllMotion() { // library marker kkossev.motionLib, line 125
    logDebug 'refreshAllMotion()' // library marker kkossev.motionLib, line 126
    List<String> cmds = [] // library marker kkossev.motionLib, line 127
    return cmds // library marker kkossev.motionLib, line 128
} // library marker kkossev.motionLib, line 129

public void motionInitializeVars( boolean fullInit = false ) { // library marker kkossev.motionLib, line 131
    logDebug "motionInitializeVars()... fullInit = ${fullInit}" // library marker kkossev.motionLib, line 132
    if (device.hasCapability('MotionSensor')) { // library marker kkossev.motionLib, line 133
        if (fullInit == true || settings.motionReset == null) { device.updateSetting('motionReset', false) } // library marker kkossev.motionLib, line 134
        if (fullInit == true || settings.invertMotion == null) { device.updateSetting('invertMotion', false) } // library marker kkossev.motionLib, line 135
        if (fullInit == true || settings.motionResetTimer == null) { device.updateSetting('motionResetTimer', 60) } // library marker kkossev.motionLib, line 136
    } // library marker kkossev.motionLib, line 137
} // library marker kkossev.motionLib, line 138

// ~~~~~ end include (180) kkossev.motionLib ~~~~~

// ~~~~~ start include (171) kkossev.batteryLib ~~~~~
/* groovylint-disable CompileStatic, CouldBeSwitchStatement, DuplicateListLiteral, DuplicateNumberLiteral, DuplicateStringLiteral, ImplicitClosureParameter, ImplicitReturnStatement, Instanceof, LineLength, MethodCount, MethodSize, NoDouble, NoFloat, NoJavaUtilDate, NoWildcardImports, ParameterCount, ParameterName, PublicMethodsBeforeNonPublicMethods, UnnecessaryElseStatement, UnnecessaryGetter, UnnecessaryObjectReferences, UnnecessaryPublicModifier, UnnecessarySetter, UnusedImport */ // library marker kkossev.batteryLib, line 1
library( // library marker kkossev.batteryLib, line 2
    base: 'driver', author: 'Krassimir Kossev', category: 'zigbee', description: 'Zigbee Battery Library', name: 'batteryLib', namespace: 'kkossev', // library marker kkossev.batteryLib, line 3
    importUrl: 'https://raw.githubusercontent.com/kkossev/Hubitat/refs/heads/development/Libraries/batteryLib.groovy', documentationLink: 'https://github.com/kkossev/Hubitat/wiki/libraries-batteryLib', // library marker kkossev.batteryLib, line 4
    version: '3.2.4' // library marker kkossev.batteryLib, line 5
) // library marker kkossev.batteryLib, line 6
/* // library marker kkossev.batteryLib, line 7
 *  Zigbee Battery Library // library marker kkossev.batteryLib, line 8
 * // library marker kkossev.batteryLib, line 9
 *  Licensed Virtual the Apache License, Version 2.0 // library marker kkossev.batteryLib, line 10
 * // library marker kkossev.batteryLib, line 11
 * ver. 3.0.0  2024-04-06 kkossev  - added batteryLib.groovy // library marker kkossev.batteryLib, line 12
 * ver. 3.0.1  2024-04-06 kkossev  - customParsePowerCluster bug fix // library marker kkossev.batteryLib, line 13
 * ver. 3.0.2  2024-04-14 kkossev  - batteryPercentage bug fix (was x2); added bVoltCtr; added battertRefresh // library marker kkossev.batteryLib, line 14
 * ver. 3.2.0  2024-05-21 kkossev  - commonLib 3.2.0 allignment; added lastBattery; added handleTuyaBatteryLevel // library marker kkossev.batteryLib, line 15
 * ver. 3.2.1  2024-07-06 kkossev  - added tuyaToBatteryLevel and handleTuyaBatteryLevel; added batteryInitializeVars // library marker kkossev.batteryLib, line 16
 * ver. 3.2.2  2024-07-18 kkossev  - added BatteryVoltage and BatteryDelay device capability checks // library marker kkossev.batteryLib, line 17
 * ver. 3.2.3  2025-07-13 kkossev  - bug fix: corrected runIn method name from 'sendDelayedBatteryEvent' to 'sendDelayedBatteryPercentageEvent' // library marker kkossev.batteryLib, line 18
 * ver. 3.2.4  2026-08-23 kkossev  - bug fix: non-Tuya battery percentage is now rounded instead of truncated (raw 1 was reported as 0%) // library marker kkossev.batteryLib, line 19
 * // library marker kkossev.batteryLib, line 20
 *                                   TODO: add an Advanced Option resetBatteryToZeroWhenOffline // library marker kkossev.batteryLib, line 21
 *                                   TODO: battery voltage low/high limits configuration // library marker kkossev.batteryLib, line 22
*/ // library marker kkossev.batteryLib, line 23

static String batteryLibVersion()   { '3.2.4' } // library marker kkossev.batteryLib, line 25
static String batteryLibStamp() { '2026/08/23 3:43 PM' } // library marker kkossev.batteryLib, line 26

metadata { // library marker kkossev.batteryLib, line 28
    capability 'Battery' // library marker kkossev.batteryLib, line 29
    attribute  'batteryVoltage', 'number' // library marker kkossev.batteryLib, line 30
    attribute  'lastBattery', 'date'         // last battery event time - added in 3.2.0 05/21/2024 // library marker kkossev.batteryLib, line 31
    // no commands // library marker kkossev.batteryLib, line 32
    preferences { // library marker kkossev.batteryLib, line 33
        if (device && advancedOptions == true) { // library marker kkossev.batteryLib, line 34
            if ('BatteryVoltage' in DEVICE?.capabilities) { // library marker kkossev.batteryLib, line 35
                input name: 'voltageToPercent', type: 'bool', title: '<b>Battery Voltage to Percentage</b>', defaultValue: false, description: 'Convert battery voltage to battery Percentage remaining.' // library marker kkossev.batteryLib, line 36
            } // library marker kkossev.batteryLib, line 37
            if ('BatteryDelay' in DEVICE?.capabilities) { // library marker kkossev.batteryLib, line 38
                input(name: 'batteryDelay', type: 'enum', title: '<b>Battery Events Delay</b>', description:'Select the Battery Events Delay<br>(default is <b>no delay</b>)', options: DelayBatteryOpts.options, defaultValue: DelayBatteryOpts.defaultValue) // library marker kkossev.batteryLib, line 39
            } // library marker kkossev.batteryLib, line 40
        } // library marker kkossev.batteryLib, line 41
    } // library marker kkossev.batteryLib, line 42
} // library marker kkossev.batteryLib, line 43

@Field static final Map DelayBatteryOpts = [ defaultValue: 0, options: [0: 'No delay', 30: '30 seconds', 3600: '1 hour', 14400: '4 hours', 28800: '8 hours', 43200: '12 hours']] // library marker kkossev.batteryLib, line 45

public void standardParsePowerCluster(final Map descMap) { // library marker kkossev.batteryLib, line 47
    if (descMap.value == null || descMap.value == 'FFFF') { return } // invalid or unknown value // library marker kkossev.batteryLib, line 48
    final int rawValue = hexStrToUnsignedInt(descMap.value) // library marker kkossev.batteryLib, line 49
    if (descMap.attrId == '0020') { // battery voltage // library marker kkossev.batteryLib, line 50
        state.lastRx['batteryTime'] = new Date().getTime() // library marker kkossev.batteryLib, line 51
        state.stats['bVoltCtr'] = (state.stats['bVoltCtr'] ?: 0) + 1 // library marker kkossev.batteryLib, line 52
        sendBatteryVoltageEvent(rawValue) // library marker kkossev.batteryLib, line 53
        if ((settings.voltageToPercent ?: false) == true) { // library marker kkossev.batteryLib, line 54
            sendBatteryVoltageEvent(rawValue, convertToPercent = true) // library marker kkossev.batteryLib, line 55
        } // library marker kkossev.batteryLib, line 56
    } // library marker kkossev.batteryLib, line 57
    else if (descMap.attrId == '0021') { // battery percentage // library marker kkossev.batteryLib, line 58
        state.lastRx['batteryTime'] = new Date().getTime() // library marker kkossev.batteryLib, line 59
        state.stats['battCtr'] = (state.stats['battCtr'] ?: 0) + 1 // library marker kkossev.batteryLib, line 60
        if (isTuya()) { // library marker kkossev.batteryLib, line 61
            sendBatteryPercentageEvent(rawValue) // library marker kkossev.batteryLib, line 62
        } // library marker kkossev.batteryLib, line 63
        else { // library marker kkossev.batteryLib, line 64
            sendBatteryPercentageEvent(Math.round(rawValue / 2.0) as int) // library marker kkossev.batteryLib, line 65
        } // library marker kkossev.batteryLib, line 66
    } // library marker kkossev.batteryLib, line 67
    else { // library marker kkossev.batteryLib, line 68
        logWarn "customParsePowerCluster: zigbee received unknown Power cluster attribute 0x${descMap.attrId} (value ${descMap.value})" // library marker kkossev.batteryLib, line 69
    } // library marker kkossev.batteryLib, line 70
} // library marker kkossev.batteryLib, line 71

public void sendBatteryVoltageEvent(final int rawValue, boolean convertToPercent=false) { // library marker kkossev.batteryLib, line 73
    logDebug "batteryVoltage = ${(double)rawValue / 10.0} V" // library marker kkossev.batteryLib, line 74
    final Date lastBattery = new Date() // library marker kkossev.batteryLib, line 75
    Map result = [:] // library marker kkossev.batteryLib, line 76
    BigDecimal volts = safeToBigDecimal(rawValue) / 10G // library marker kkossev.batteryLib, line 77
    if (rawValue != 0 && rawValue != 255) { // library marker kkossev.batteryLib, line 78
        BigDecimal minVolts = 2.2 // library marker kkossev.batteryLib, line 79
        BigDecimal maxVolts = 3.2 // library marker kkossev.batteryLib, line 80
        BigDecimal pct = (volts - minVolts) / (maxVolts - minVolts) // library marker kkossev.batteryLib, line 81
        int roundedPct = Math.round(pct * 100) // library marker kkossev.batteryLib, line 82
        if (roundedPct <= 0) { roundedPct = 1 } // library marker kkossev.batteryLib, line 83
        if (roundedPct > 100) { roundedPct = 100 } // library marker kkossev.batteryLib, line 84
        if (convertToPercent == true) { // library marker kkossev.batteryLib, line 85
            result.value = Math.min(100, roundedPct) // library marker kkossev.batteryLib, line 86
            result.name = 'battery' // library marker kkossev.batteryLib, line 87
            result.unit  = '%' // library marker kkossev.batteryLib, line 88
            result.descriptionText = "battery is ${roundedPct} %" // library marker kkossev.batteryLib, line 89
        } // library marker kkossev.batteryLib, line 90
        else { // library marker kkossev.batteryLib, line 91
            result.value = volts // library marker kkossev.batteryLib, line 92
            result.name = 'batteryVoltage' // library marker kkossev.batteryLib, line 93
            result.unit  = 'V' // library marker kkossev.batteryLib, line 94
            result.descriptionText = "battery is ${volts} Volts" // library marker kkossev.batteryLib, line 95
        } // library marker kkossev.batteryLib, line 96
        result.type = 'physical' // library marker kkossev.batteryLib, line 97
        result.isStateChange = true // library marker kkossev.batteryLib, line 98
        logInfo "${result.descriptionText}" // library marker kkossev.batteryLib, line 99
        sendEvent(result) // library marker kkossev.batteryLib, line 100
        sendEvent(name: 'lastBattery', value: lastBattery) // library marker kkossev.batteryLib, line 101
    } // library marker kkossev.batteryLib, line 102
    else { // library marker kkossev.batteryLib, line 103
        logWarn "ignoring BatteryResult(${rawValue})" // library marker kkossev.batteryLib, line 104
    } // library marker kkossev.batteryLib, line 105
} // library marker kkossev.batteryLib, line 106

public void sendBatteryPercentageEvent(final int batteryPercent, boolean isDigital=false) { // library marker kkossev.batteryLib, line 108
    if ((batteryPercent as int) == 255) { // library marker kkossev.batteryLib, line 109
        logWarn "ignoring battery report raw=${batteryPercent}" // library marker kkossev.batteryLib, line 110
        return // library marker kkossev.batteryLib, line 111
    } // library marker kkossev.batteryLib, line 112
    final Date lastBattery = new Date() // library marker kkossev.batteryLib, line 113
    Map map = [:] // library marker kkossev.batteryLib, line 114
    map.name = 'battery' // library marker kkossev.batteryLib, line 115
    map.timeStamp = now() // library marker kkossev.batteryLib, line 116
    map.value = batteryPercent < 0 ? 0 : batteryPercent > 100 ? 100 : (batteryPercent as int) // library marker kkossev.batteryLib, line 117
    map.unit  = '%' // library marker kkossev.batteryLib, line 118
    map.type = isDigital ? 'digital' : 'physical' // library marker kkossev.batteryLib, line 119
    map.descriptionText = "${map.name} is ${map.value} ${map.unit}" // library marker kkossev.batteryLib, line 120
    map.isStateChange = true // library marker kkossev.batteryLib, line 121
    // // library marker kkossev.batteryLib, line 122
    Object latestBatteryEvent = device.currentState('battery') // library marker kkossev.batteryLib, line 123
    Long latestBatteryEventTime = latestBatteryEvent != null ? latestBatteryEvent.getDate().getTime() : now() // library marker kkossev.batteryLib, line 124
    //log.debug "battery latest state timeStamp is ${latestBatteryTime} now is ${now()}" // library marker kkossev.batteryLib, line 125
    int timeDiff = ((now() - latestBatteryEventTime) / 1000) as int // library marker kkossev.batteryLib, line 126
    if (settings?.batteryDelay == null || (settings?.batteryDelay as int) == 0 || timeDiff > (settings?.batteryDelay as int)) { // library marker kkossev.batteryLib, line 127
        // send it now! // library marker kkossev.batteryLib, line 128
        sendDelayedBatteryPercentageEvent(map) // library marker kkossev.batteryLib, line 129
        sendEvent(name: 'lastBattery', value: lastBattery) // library marker kkossev.batteryLib, line 130
    } // library marker kkossev.batteryLib, line 131
    else { // library marker kkossev.batteryLib, line 132
        int delayedTime = (settings?.batteryDelay as int) - timeDiff // library marker kkossev.batteryLib, line 133
        map.delayed = delayedTime // library marker kkossev.batteryLib, line 134
        map.descriptionText += " [delayed ${map.delayed} seconds]" // library marker kkossev.batteryLib, line 135
        map.lastBattery = lastBattery // library marker kkossev.batteryLib, line 136
        logDebug "this  battery event (${map.value}%) will be delayed ${delayedTime} seconds" // library marker kkossev.batteryLib, line 137
        runIn(delayedTime, 'sendDelayedBatteryPercentageEvent', [overwrite: true, data: map]) // library marker kkossev.batteryLib, line 138
    } // library marker kkossev.batteryLib, line 139
} // library marker kkossev.batteryLib, line 140

private void sendDelayedBatteryPercentageEvent(Map map) { // library marker kkossev.batteryLib, line 142
    logInfo "${map.descriptionText}" // library marker kkossev.batteryLib, line 143
    //map.each {log.trace "$it"} // library marker kkossev.batteryLib, line 144
    sendEvent(map) // library marker kkossev.batteryLib, line 145
    sendEvent(name: 'lastBattery', value: map.lastBattery) // library marker kkossev.batteryLib, line 146
} // library marker kkossev.batteryLib, line 147

/* groovylint-disable-next-line UnusedPrivateMethod */ // library marker kkossev.batteryLib, line 149
private void sendDelayedBatteryVoltageEvent(Map map) { // library marker kkossev.batteryLib, line 150
    logInfo "${map.descriptionText}" // library marker kkossev.batteryLib, line 151
    //map.each {log.trace "$it"} // library marker kkossev.batteryLib, line 152
    sendEvent(map) // library marker kkossev.batteryLib, line 153
    sendEvent(name: 'lastBattery', value: map.lastBattery) // library marker kkossev.batteryLib, line 154
} // library marker kkossev.batteryLib, line 155

public int tuyaToBatteryLevel(int fncmd) { // library marker kkossev.batteryLib, line 157
    int rawValue = fncmd // library marker kkossev.batteryLib, line 158
    switch (fncmd) { // library marker kkossev.batteryLib, line 159
        case 0: rawValue = 100; break // Battery Full // library marker kkossev.batteryLib, line 160
        case 1: rawValue = 75;  break // Battery High // library marker kkossev.batteryLib, line 161
        case 2: rawValue = 50;  break // Battery Medium // library marker kkossev.batteryLib, line 162
        case 3: rawValue = 25;  break // Battery Low // library marker kkossev.batteryLib, line 163
        case 4: rawValue = 100; break // Tuya 3 in 1 -> USB powered // library marker kkossev.batteryLib, line 164
        // for all other values >4 we will use the raw value, expected to be the real battery level 4..100% // library marker kkossev.batteryLib, line 165
    } // library marker kkossev.batteryLib, line 166
    return rawValue // library marker kkossev.batteryLib, line 167
} // library marker kkossev.batteryLib, line 168

public void handleTuyaBatteryLevel(int fncmd) { // library marker kkossev.batteryLib, line 170
    int rawValue = tuyaToBatteryLevel(fncmd) // library marker kkossev.batteryLib, line 171
    sendBatteryPercentageEvent(rawValue) // library marker kkossev.batteryLib, line 172
} // library marker kkossev.batteryLib, line 173

public void batteryInitializeVars( boolean fullInit = false ) { // library marker kkossev.batteryLib, line 175
    logDebug "batteryInitializeVars()... fullInit = ${fullInit}" // library marker kkossev.batteryLib, line 176
    if (device.hasCapability('Battery')) { // library marker kkossev.batteryLib, line 177
        if (fullInit || settings?.voltageToPercent == null) { device.updateSetting('voltageToPercent', false) } // library marker kkossev.batteryLib, line 178
        if (fullInit || settings?.batteryDelay == null) { device.updateSetting('batteryDelay', [value: DelayBatteryOpts.defaultValue.toString(), type: 'enum']) } // library marker kkossev.batteryLib, line 179
    } // library marker kkossev.batteryLib, line 180
} // library marker kkossev.batteryLib, line 181

public List<String> batteryRefresh() { // library marker kkossev.batteryLib, line 183
    List<String> cmds = [] // library marker kkossev.batteryLib, line 184
    cmds += zigbee.readAttribute(0x0001, 0x0020, [:], delay = 100)         // battery voltage // library marker kkossev.batteryLib, line 185
    cmds += zigbee.readAttribute(0x0001, 0x0021, [:], delay = 100)         // battery percentage // library marker kkossev.batteryLib, line 186
    return cmds // library marker kkossev.batteryLib, line 187
} // library marker kkossev.batteryLib, line 188

// ~~~~~ end include (171) kkossev.batteryLib ~~~~~

// ~~~~~ start include (168) kkossev.illuminanceLib ~~~~~
/* groovylint-disable CompileStatic, CouldBeSwitchStatement, DuplicateListLiteral, DuplicateNumberLiteral, DuplicateStringLiteral, ImplicitClosureParameter, ImplicitReturnStatement, Instanceof, LineLength, MethodCount, MethodSize, NoDouble, NoFloat, NoWildcardImports, ParameterCount, ParameterName, PublicMethodsBeforeNonPublicMethods, UnnecessaryElseStatement, UnnecessaryGetter, UnnecessaryPublicModifier, UnnecessarySetter, UnusedImport */ // library marker kkossev.illuminanceLib, line 1
library( // library marker kkossev.illuminanceLib, line 2
    base: 'driver', author: 'Krassimir Kossev', category: 'zigbee', description: 'Zigbee Illuminance Library', name: 'illuminanceLib', namespace: 'kkossev', // library marker kkossev.illuminanceLib, line 3
    importUrl: 'https://raw.githubusercontent.com/kkossev/hubitat/development/libraries/illuminanceLib.groovy', documentationLink: '', // library marker kkossev.illuminanceLib, line 4
    version: '3.2.2' // library marker kkossev.illuminanceLib, line 5
) // library marker kkossev.illuminanceLib, line 6
/* // library marker kkossev.illuminanceLib, line 7
 *  Zigbee Illuminance Library // library marker kkossev.illuminanceLib, line 8
 * // library marker kkossev.illuminanceLib, line 9
 *  Licensed Virtual the Apache License, Version 2.0 (the "License"); you may not use this file except // library marker kkossev.illuminanceLib, line 10
 *  in compliance with the License. You may obtain a copy of the License at: // library marker kkossev.illuminanceLib, line 11
 * // library marker kkossev.illuminanceLib, line 12
 *      http://www.apache.org/licenses/LICENSE-2.0 // library marker kkossev.illuminanceLib, line 13
 * // library marker kkossev.illuminanceLib, line 14
 *  Unless required by applicable law or agreed to in writing, software distributed under the License is distributed // library marker kkossev.illuminanceLib, line 15
 *  on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License // library marker kkossev.illuminanceLib, line 16
 *  for the specific language governing permissions and limitations under the License. // library marker kkossev.illuminanceLib, line 17
 * // library marker kkossev.illuminanceLib, line 18
 * ver. 3.0.0  2024-04-06 kkossev  - added illuminanceLib.groovy // library marker kkossev.illuminanceLib, line 19
 * ver. 3.2.0  2024-05-28 kkossev  - commonLib 3.2.0 allignment; added capability 'IlluminanceMeasurement'; added illuminanceRefresh() // library marker kkossev.illuminanceLib, line 20
 * ver. 3.2.1  2024-07-06 kkossev  - added illuminanceCoeff; added luxThreshold and illuminanceCoeff to preferences (if applicable) // library marker kkossev.illuminanceLib, line 21
 * ver. 3.2.2  2026-08-03 kkossev  - (BUGS.md B10) illuminanceThreshold UI default corrected from 5 to 10 lx; (BUGS.md A4) a lux threshold of 0 (no filtering) is no longer silently replaced by the default; bugfix (2026-08-23): the first event after the states are cleared is no longer delayed by minReportingTime // library marker kkossev.illuminanceLib, line 22
 * // library marker kkossev.illuminanceLib, line 23
 *                                   TODO: check illuminanceInitializeVars() and illuminanceProcessTuyaDP() usage // library marker kkossev.illuminanceLib, line 24
*/ // library marker kkossev.illuminanceLib, line 25

static String illuminanceLibVersion()   { '3.2.2' } // library marker kkossev.illuminanceLib, line 27
static String illuminanceLibStamp() { '2026/08/03 11:46 PM' } // library marker kkossev.illuminanceLib, line 28

metadata { // library marker kkossev.illuminanceLib, line 30
    capability 'IlluminanceMeasurement' // library marker kkossev.illuminanceLib, line 31
    // no attributes // library marker kkossev.illuminanceLib, line 32
    // no commands // library marker kkossev.illuminanceLib, line 33
    preferences { // library marker kkossev.illuminanceLib, line 34
        if (device) { // library marker kkossev.illuminanceLib, line 35
            // note: only 'illuminanceThreshold':false in a device profile 'preferences' map is meaningful here - it hides the input; declaring it as 'true' or omitting the key altogether behave identically // library marker kkossev.illuminanceLib, line 36
            if ((DEVICE?.capabilities?.IlluminanceMeasurement == true) && (DEVICE?.preferences.illuminanceThreshold != false) && !(DEVICE?.device?.isDepricated == true)) { // library marker kkossev.illuminanceLib, line 37
                input('illuminanceThreshold', 'number', title: '<b>Lux threshold</b>', description: 'Minimum change in the lux which will trigger an event', range: '0..999', defaultValue: 10) // library marker kkossev.illuminanceLib, line 38
                if (advancedOptions) { // library marker kkossev.illuminanceLib, line 39
                    input('illuminanceCoeff', 'decimal', title: '<b>Illuminance Correction Coefficient</b>', description: 'Illuminance correction coefficient, range (0.10..10.00)', range: '0.10..10.00', defaultValue: 1.00) // library marker kkossev.illuminanceLib, line 40
                    input('illuminanceMinReportingTime', 'number', title: '<b>Illuminance Minimum Reporting Time</b>', description: 'Minimum time (seconds) between illuminance events; overrides the shared Minimum Reporting Time for illuminance only', range: '1..3600', defaultValue: DEFAULT_ILLUMINANCE_MIN_REPORTING_TIME) // library marker kkossev.illuminanceLib, line 41
                } // library marker kkossev.illuminanceLib, line 42
            } // library marker kkossev.illuminanceLib, line 43
        } // library marker kkossev.illuminanceLib, line 44
    } // library marker kkossev.illuminanceLib, line 45
} // library marker kkossev.illuminanceLib, line 46

@Field static final Integer DEFAULT_ILLUMINANCE_THRESHOLD = 10 // library marker kkossev.illuminanceLib, line 48
@Field static final Integer DEFAULT_ILLUMINANCE_MIN_REPORTING_TIME = 10 // library marker kkossev.illuminanceLib, line 49

void standardParseIlluminanceCluster(final Map descMap) { // library marker kkossev.illuminanceLib, line 51
    if (descMap.value == null || descMap.value == 'FFFF') { return } // invalid or unknown value // library marker kkossev.illuminanceLib, line 52
    final int value = hexStrToUnsignedInt(descMap.value) // library marker kkossev.illuminanceLib, line 53
    int lux = value > 0 ? Math.round(Math.pow(10, (value / 10000))) : 0 // library marker kkossev.illuminanceLib, line 54
    handleIlluminanceEvent(lux) // library marker kkossev.illuminanceLib, line 55
} // library marker kkossev.illuminanceLib, line 56

void handleIlluminanceEvent(int illuminance, boolean isDigital=false) { // library marker kkossev.illuminanceLib, line 58
    Map eventMap = [:] // library marker kkossev.illuminanceLib, line 59
    if (state.stats != null) { state.stats['illumCtr'] = (state.stats['illumCtr'] ?: 0) + 1 } else { state.stats = [:] } // library marker kkossev.illuminanceLib, line 60
    eventMap.name = 'illuminance' // library marker kkossev.illuminanceLib, line 61
    Integer illumCorrected = Math.round((illuminance * ((settings?.illuminanceCoeff ?: 1.00) as float))) // library marker kkossev.illuminanceLib, line 62
    eventMap.value  = illumCorrected // library marker kkossev.illuminanceLib, line 63
    eventMap.type = isDigital ? 'digital' : 'physical' // library marker kkossev.illuminanceLib, line 64
    eventMap.unit = 'lx' // library marker kkossev.illuminanceLib, line 65
    eventMap.descriptionText = "${eventMap.name} is ${eventMap.value} ${eventMap.unit}" // library marker kkossev.illuminanceLib, line 66
    boolean isRefresh = state.states['isRefresh'] == true // library marker kkossev.illuminanceLib, line 67
    if (isRefresh) { // library marker kkossev.illuminanceLib, line 68
        eventMap.descriptionText += ' [refresh]' // library marker kkossev.illuminanceLib, line 69
        eventMap.isStateChange = true // library marker kkossev.illuminanceLib, line 70
    } // library marker kkossev.illuminanceLib, line 71
    Integer minTime = (settings?.illuminanceMinReportingTime != null ? settings.illuminanceMinReportingTime : (settings?.minReportingTime ?: DEFAULT_MIN_REPORTING_TIME)) as int    // illuminance-specific override takes precedence over the shared minReportingTime // library marker kkossev.illuminanceLib, line 72
    // a null lastRx time means there is no previous event to space this one from - send it right away instead of queueing it for minTime seconds // library marker kkossev.illuminanceLib, line 73
    Integer timeElapsed = state.lastRx['illumTime'] != null ? Math.round((now() - (state.lastRx['illumTime'] as long)) / 1000) as Integer : minTime // library marker kkossev.illuminanceLib, line 74
    Integer timeRamaining = (minTime - timeElapsed) as Integer // library marker kkossev.illuminanceLib, line 75
    Integer lastIllum = device.currentValue('illuminance') as Integer    // null when the attribute was never set - the first report must be published to establish the baseline // library marker kkossev.illuminanceLib, line 76
    Integer threshold = (settings?.illuminanceThreshold != null ? settings.illuminanceThreshold : DEFAULT_ILLUMINANCE_THRESHOLD) as int    // 0 is a valid threshold, meaning 'no filtering' // library marker kkossev.illuminanceLib, line 77
    if (!isRefresh && lastIllum != null) { // library marker kkossev.illuminanceLib, line 78
        Integer delta = Math.abs(lastIllum - illumCorrected) // library marker kkossev.illuminanceLib, line 79
        if (delta < threshold) { // library marker kkossev.illuminanceLib, line 80
            logDebug "<b>skipped</b> illuminance ${illumCorrected}, less than delta ${threshold} (lastIllum=${lastIllum}, delta=${delta})" // library marker kkossev.illuminanceLib, line 81
            return // library marker kkossev.illuminanceLib, line 82
        } // library marker kkossev.illuminanceLib, line 83
    } // library marker kkossev.illuminanceLib, line 84
    if (isRefresh || timeElapsed >= minTime) { // library marker kkossev.illuminanceLib, line 85
        logInfo "${eventMap.descriptionText}" // library marker kkossev.illuminanceLib, line 86
        unschedule('sendDelayedIllumEvent')        //get rid of stale queued reports // library marker kkossev.illuminanceLib, line 87
        state.lastRx['illumTime'] = now() // library marker kkossev.illuminanceLib, line 88
        sendEvent(eventMap) // library marker kkossev.illuminanceLib, line 89
    } // library marker kkossev.illuminanceLib, line 90
    else {         // queue the event // library marker kkossev.illuminanceLib, line 91
        eventMap.type = 'delayed' // library marker kkossev.illuminanceLib, line 92
        logDebug "${device.displayName} delaying ${timeRamaining} seconds event : ${eventMap}" // library marker kkossev.illuminanceLib, line 93
        runIn(timeRamaining, 'sendDelayedIllumEvent',  [overwrite: true, data: eventMap]) // library marker kkossev.illuminanceLib, line 94
    } // library marker kkossev.illuminanceLib, line 95
} // library marker kkossev.illuminanceLib, line 96

/* groovylint-disable-next-line UnusedPrivateMethod */ // library marker kkossev.illuminanceLib, line 98
private void sendDelayedIllumEvent(Map eventMap) { // library marker kkossev.illuminanceLib, line 99
    logInfo "${eventMap.descriptionText} (${eventMap.type})" // library marker kkossev.illuminanceLib, line 100
    state.lastRx['illumTime'] = now()     // TODO - -(minReportingTimeHumidity * 2000) // library marker kkossev.illuminanceLib, line 101
    sendEvent(eventMap) // library marker kkossev.illuminanceLib, line 102
} // library marker kkossev.illuminanceLib, line 103

@Field static final Map tuyaIlluminanceOpts = [0: 'low', 1: 'medium', 2: 'high'] // library marker kkossev.illuminanceLib, line 105

/* groovylint-disable-next-line UnusedMethodParameter */ // library marker kkossev.illuminanceLib, line 107
void illuminanceProcessTuyaDP(final Map descMap, int dp, int dp_id, int fncmd) { // library marker kkossev.illuminanceLib, line 108
    switch (dp) { // library marker kkossev.illuminanceLib, line 109
        case 0x01 : // on/off // library marker kkossev.illuminanceLib, line 110
            if (DEVICE_TYPE in  ['LightSensor']) { // library marker kkossev.illuminanceLib, line 111
                logDebug "LightSensor BrightnessLevel = ${tuyaIlluminanceOpts[fncmd as int]} (${fncmd})" // library marker kkossev.illuminanceLib, line 112
            } // library marker kkossev.illuminanceLib, line 113
            else { // library marker kkossev.illuminanceLib, line 114
                sendSwitchEvent(fncmd) // library marker kkossev.illuminanceLib, line 115
            } // library marker kkossev.illuminanceLib, line 116
            break // library marker kkossev.illuminanceLib, line 117
        case 0x02 : // library marker kkossev.illuminanceLib, line 118
            if (DEVICE_TYPE in  ['LightSensor']) { // library marker kkossev.illuminanceLib, line 119
                handleIlluminanceEvent(fncmd) // library marker kkossev.illuminanceLib, line 120
            } // library marker kkossev.illuminanceLib, line 121
            else { // library marker kkossev.illuminanceLib, line 122
                logDebug "Tuya cmd: dp=${dp} value=${fncmd} descMap.data = ${descMap?.data}" // library marker kkossev.illuminanceLib, line 123
            } // library marker kkossev.illuminanceLib, line 124
            break // library marker kkossev.illuminanceLib, line 125
        case 0x04 : // battery // library marker kkossev.illuminanceLib, line 126
            sendBatteryPercentageEvent(fncmd) // library marker kkossev.illuminanceLib, line 127
            break // library marker kkossev.illuminanceLib, line 128
        default : // library marker kkossev.illuminanceLib, line 129
            logWarn "<b>NOT PROCESSED</b> Tuya cmd: dp=${dp} value=${fncmd} descMap.data = ${descMap?.data}" // library marker kkossev.illuminanceLib, line 130
            break // library marker kkossev.illuminanceLib, line 131
    } // library marker kkossev.illuminanceLib, line 132
} // library marker kkossev.illuminanceLib, line 133

void illuminanceInitializeVars( boolean fullInit = false ) { // library marker kkossev.illuminanceLib, line 135
    logDebug "illuminanceInitializeVars()... fullInit = ${fullInit}" // library marker kkossev.illuminanceLib, line 136
    if (DEVICE?.capabilities?.IlluminanceMeasurement == true) { // library marker kkossev.illuminanceLib, line 137
        if (fullInit || settings?.minReportingTime == null) { device.updateSetting('minReportingTime', [value:DEFAULT_MIN_REPORTING_TIME, type:'number']) } // defined in commonLib // library marker kkossev.illuminanceLib, line 138
        if (fullInit || settings?.maxReportingTime == null) { device.updateSetting('maxReportingTime', [value:DEFAULT_MAX_REPORTING_TIME, type:'number']) } // library marker kkossev.illuminanceLib, line 139
        if (fullInit || settings?.illuminanceThreshold == null) { device.updateSetting('illuminanceThreshold', [value:DEFAULT_ILLUMINANCE_THRESHOLD, type:'number']) } // library marker kkossev.illuminanceLib, line 140
        if (fullInit || settings?.illuminanceCoeff == null) { device.updateSetting('illuminanceCoeff', [value:1.00, type:'decimal']) } // library marker kkossev.illuminanceLib, line 141
        if (fullInit || settings?.illuminanceMinReportingTime == null) { device.updateSetting('illuminanceMinReportingTime', [value:DEFAULT_ILLUMINANCE_MIN_REPORTING_TIME, type:'number']) } // library marker kkossev.illuminanceLib, line 142
    } // library marker kkossev.illuminanceLib, line 143
} // library marker kkossev.illuminanceLib, line 144

List<String> illuminanceRefresh() { // library marker kkossev.illuminanceLib, line 146
    List<String> cmds = [] // library marker kkossev.illuminanceLib, line 147
    cmds = zigbee.readAttribute(0x0400, 0x0000, [:], delay = 200) // illuminance // library marker kkossev.illuminanceLib, line 148
    return cmds // library marker kkossev.illuminanceLib, line 149
} // library marker kkossev.illuminanceLib, line 150

// ~~~~~ end include (168) kkossev.illuminanceLib ~~~~~
