# GameBlock
Android 8+ DNS advertisement filter using a local VPN and AdGuard public filtering DNS. No root. DNS requests go to 94.140.14.14 or 94.140.15.15 via UDP, not encrypted. Other traffic bypasses this VPN. Some ads, custom DNS, TCP DNS and rewarded ads may not work. Cannot use simultaneously with another VPN. Build with Gradle 8.9 and Android SDK 35. Experimental, not device tested.

## v0.2
Opt-in accessibility assistant: selected apps only, explicit Skip Ad / Close Ad buttons only. No simulated reward events, hidden taps, screen recording or upload. Stop VPN while using rewarded ads. Android accessibility permission is required. Device testing pending.

## v0.3
Manual observation for a single chosen app, up to 10 minutes. Records only visible explicit ad skip/close button appearances and user-reported reward outcome. No network capture, reward callback interception, replay, or hidden UI data. Observation disables automatic skip and requests VPN stop. Copy or delete report locally. APK signing key is ephemeral, so prior version may need uninstall.
