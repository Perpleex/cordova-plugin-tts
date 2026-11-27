/*
    Cordova Text-to-Speech Plugin
    https://github.com/vilic/cordova-plugin-tts
 
    by VILIC VANE
    https://github.com/vilic
 
    MIT License
*/

#import <Cordova/CDV.h>
#import <Cordova/CDVAvailability.h>
#import "CDVTTS.h"

@implementation CDVTTS

- (void)pluginInitialize {
    synthesizer = [AVSpeechSynthesizer new];
    synthesizer.delegate = self;
}

/**
 * Puts the audio session back to Ambient once an utterance is over (Ambient follows the silent mode), without
 * deactivating it: deactivating while other audio runs (e.g. a web view's music) blocks the main thread ~0.6-0.9 s
 * before iOS gives up, freezing the app at every sentence. A PlayAndRecord session (an app recording the microphone)
 * is left as it is, so that speaking does not stop the recording.
 */
- (void)restoreAmbientSession {
    AVAudioSession* session = [AVAudioSession sharedInstance];
    if (![session.category isEqualToString:AVAudioSessionCategoryPlayAndRecord]) {
        [session setCategory:AVAudioSessionCategoryAmbient withOptions:0 error:nil];
    }
}

- (void)speechSynthesizer:(AVSpeechSynthesizer*)synthesizer didFinishSpeechUtterance:(AVSpeechUtterance*)utterance {
    CDVPluginResult* result = [CDVPluginResult resultWithStatus:CDVCommandStatus_OK];
    if (lastCallbackId) {
        [self.commandDelegate sendPluginResult:result callbackId:lastCallbackId];
        lastCallbackId = nil;
    } else {
        [self.commandDelegate sendPluginResult:result callbackId:callbackId];
        callbackId = nil;
    }

    [self restoreAmbientSession];
}

- (void)speechSynthesizer:(AVSpeechSynthesizer*)synthesizer didCancelSpeechUtterance:(AVSpeechUtterance*)utterance {
    CDVPluginResult* result = [CDVPluginResult resultWithStatus:CDVCommandStatus_ERROR messageAsString:@"ERR_ABORTED_INPLAY"];
    if (lastCallbackId) {
        [self.commandDelegate sendPluginResult:result callbackId:lastCallbackId];
        lastCallbackId = nil;
    } else {
        [self.commandDelegate sendPluginResult:result callbackId:callbackId];
        callbackId = nil;
    }

    [self restoreAmbientSession];
}

- (void)speak:(CDVInvokedUrlCommand*)command {
    
    NSDictionary* options = [command.arguments objectAtIndex:0];
    
    NSString* text = [options objectForKey:@"text"];
    NSString* locale = [options objectForKey:@"locale"];
    double rate = [[options objectForKey:@"rate"] doubleValue];
    NSString* category = [options objectForKey:@"category"];
    NSString* identifier = [options objectForKey:@"identifier"];
    double volume = [[options objectForKey:@"volume"] doubleValue];
    
    // No deactivation before speaking (see restoreAmbientSession), and a PlayAndRecord session is kept so that a
    // running microphone recording goes on. Playback mixes with the other audio instead of ducking it: the app's
    // music keeps the volume set in its settings.
    AVAudioSession* session = [AVAudioSession sharedInstance];
    if ([session.category isEqualToString:AVAudioSessionCategoryPlayAndRecord]) {
        // Already able to play.
    } else if ([category isEqualToString:@"ambient"]) {
        [session setCategory:AVAudioSessionCategoryAmbient withOptions:0 error:nil];
    } else {
        [session setCategory:AVAudioSessionCategoryPlayback
                 withOptions:AVAudioSessionCategoryOptionMixWithOthers error:nil];
    }

    if (callbackId) {
        //lastCallbackId = callbackId;
    }
    
    callbackId = command.callbackId;
    
    [synthesizer stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
    
    
    double pitch = [[options objectForKey:@"pitch"] doubleValue];
    
    if (!locale || (id)locale == [NSNull null]) {
        locale = @"en-US";
    }
    
    if (!rate) {
        rate = 1.0;
    }
    
    if (!volume) {
        volume = 1.0;
    }
    
    if (!pitch) {
        pitch = 1.2;
    }
    
    AVSpeechUtterance* utterance = [[AVSpeechUtterance new] initWithString:text];
    if (!identifier || (id)identifier == [NSNull null]) {
        utterance.voice = [AVSpeechSynthesisVoice voiceWithLanguage:locale];
    }else{
        utterance.voice = [AVSpeechSynthesisVoice voiceWithIdentifier:identifier];
    }
    

    // Rate expression adjusted manually for a closer match to other platform.
    utterance.rate = (AVSpeechUtteranceMinimumSpeechRate * 1.5 + AVSpeechUtteranceDefaultSpeechRate) / 2.25 * rate * rate;
    utterance.volume = volume;
    // workaround for https://github.com/vilic/cordova-plugin-tts/issues/21
    if ([[[UIDevice currentDevice] systemVersion] floatValue] >= 9.0) {
       utterance.rate = utterance.rate * 2;
       // see http://stackoverflow.com/questions/26097725/avspeechuterrance-speed-in-ios-8
    }
    utterance.pitchMultiplier = pitch;
    [synthesizer speakUtterance:utterance];
}

- (void)stop:(CDVInvokedUrlCommand*)command {
    [synthesizer pauseSpeakingAtBoundary:AVSpeechBoundaryImmediate];
    [synthesizer stopSpeakingAtBoundary:AVSpeechBoundaryImmediate];
}

- (void)checkLanguage:(CDVInvokedUrlCommand *)command {
    NSArray *voices = [AVSpeechSynthesisVoice speechVoices];
    NSString *languages = @"";
    for (id voiceName in voices) {
        languages = [languages stringByAppendingString:@","];
        languages = [languages stringByAppendingString:[voiceName valueForKey:@"language"]];
    }
    if ([languages hasPrefix:@","] && [languages length] > 1) {
        languages = [languages substringFromIndex:1];
    }

    CDVPluginResult *result = [CDVPluginResult resultWithStatus:CDVCommandStatus_OK messageAsString:languages];
    [self.commandDelegate sendPluginResult:result callbackId:command.callbackId];
}

- (void)getVoices:(CDVInvokedUrlCommand *)command {
    NSString *locale = [command.arguments objectAtIndex:0];
    NSArray *voices = [AVSpeechSynthesisVoice speechVoices];

    NSMutableArray *arr = [[NSMutableArray alloc]init];
    
    if (!locale || (id)locale == [NSNull null]) {
        locale = @"en-US";
    }
    
    for (id voiceName in voices) {
        if ([[voiceName valueForKey:@"language"] isEqualToString: locale]){
            NSMutableDictionary *dict = [[NSMutableDictionary alloc]init];
            [dict setObject:[voiceName valueForKey:@"name"] forKey:@"name"];
            [dict setObject:[voiceName valueForKey:@"identifier"] forKey:@"identifier"];
            [dict setObject:[voiceName valueForKey:@"language"] forKey:@"locale"];
            [dict setObject:[voiceName valueForKey:@"quality"] forKey:@"quality"];
            [dict setObject:@(true) forKey:@"localService"];
            [dict setObject:@(0) forKey:@"latency"];
            [arr addObject:dict];
        }
    }
    
    CDVPluginResult *result = [CDVPluginResult resultWithStatus:CDVCommandStatus_OK messageAsArray:arr];
    [self.commandDelegate sendPluginResult:result callbackId:command.callbackId];
}
@end
