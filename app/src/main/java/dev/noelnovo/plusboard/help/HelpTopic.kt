package dev.noelnovo.plusboard.help

/** The articles of the help screen, in the order they are listed. */
enum class HelpTopic(
    val title: String,
    val intro: String,
    val steps: List<String> = emptyList(),
    /** Commands to run on the computer, shown so they can be copied. */
    val commands: String? = null,
    val note: String? = null,
) {
    BASICS(
        title = "How Plusboard works",
        intro = "One device is the server and the others are clients that connect to it. " +
            "Once they are connected, what you copy on one can be pasted on the others.",
        steps = listOf(
            "Install Plusboard on the other device: a Windows or Linux computer, or another Android phone.",
            "Connect both devices to the same Wi-Fi or home network.",
            "Turn on the switch on the Main screen.",
            "Tap the other device under Devices if it does not connect by itself.",
        ),
        note = "With a computer, the phone is normally the client. Nothing goes through the internet.",
    ),
    NOT_FOUND(
        title = "My device does not show up",
        intro = "Devices only find each other when they are on the same network.",
        steps = listOf(
            "Check that both devices use the same Wi-Fi. Mobile data does not work, and guest networks " +
                "usually keep devices apart.",
            "Check that Plusboard is running on the other device. On a phone, it must be in Server mode with the switch on.",
            "Turn off any VPN on both devices while you test.",
            "On a computer, allow Plusboard through the firewall: TCP port 40403 and UDP port 40404. " +
                "On Windows, also set the network as Private.",
            "Still nothing? Type the other device's IP address in Settings → Server (IP or hostname), and save.",
        ),
        note = "Some routers have \"AP isolation\" or \"client isolation\", which stops devices from " +
            "seeing each other. Turn it off in the router.",
    ),
    CANNOT_CONNECT(
        title = "It shows up but does not connect",
        intro = "The other device was found, but it does not answer or it refuses the connection.",
        steps = listOf(
            "Restart Plusboard on the other device.",
            "Check that the port is the same on both sides. It is 40403 unless you changed it.",
            "Check the computer's firewall: it must allow TCP port 40403.",
            "If the other device uses encryption, this phone needs its certificate. See \"Encrypt the connection (TLS)\".",
            "If you typed an IP address in Settings, check that it is still right. Routers can change it.",
        ),
    ),
    ENCRYPTION(
        title = "Encrypt the connection (TLS)",
        intro = "Encryption is optional on your own Wi-Fi, and recommended on a network that you share with " +
            "others. The server creates a certificate, and each phone that connects needs a copy of it.",
        steps = listOf(
            "Windows: the installer already turns encryption on. Open the image " +
                "%APPDATA%\\plusboard\\certs\\android-client.png to see the QR code.",
            "Linux: run the commands below. The last one shows the QR code. Then set enabled = true under " +
                "[tls] in ~/.config/plusboard/config.toml, and restart Plusboard.",
            "Another phone as server: turn on TLS in its Settings, save, and tap \"Show client certificate/key QR\".",
            "On this phone, go to Settings → Client, tap \"Scan certificate/key QR\" and scan the code.",
            "If you typed the server's address by hand, turn on TLS (wss) here too, and save. " +
                "Devices found automatically do not need this.",
        ),
        commands = "plusboard cert init\n" +
            "plusboard cert issue --name desktop --type server\n" +
            "plusboard cert issue --name phone --type client\n" +
            "plusboard cert qr --name phone --type client",
        note = "The QR code holds a private key. Do not share a picture of it.",
    ),
    CERTIFICATE(
        title = "Certificate errors",
        intro = "The two devices do not trust each other. This usually happens after reinstalling Plusboard or " +
            "creating the certificates again.",
        steps = listOf(
            "In Settings, delete the old certificate of that device.",
            "Show the QR code again on the server, and scan it with this phone.",
            "Check that the date and time are right on both devices.",
            "If the error is about the hostname, turn off Settings → Advanced → Verify hostname.",
        ),
    ),
    TOKEN(
        title = "The token is rejected",
        intro = "The server asks for a password, which Plusboard calls the token.",
        steps = listOf(
            "Look up the token on the server: \"Server token\" in the Settings of a phone, or token in the " +
                "config.toml of a computer.",
            "Type exactly the same one in Settings → Client → Shared token, and save.",
            "If you do not want a token, leave it empty on both devices.",
        ),
    ),
    OTHER_APPS(
        title = "What I copy in other apps is not sent",
        intro = "Android does not let apps read the clipboard in the background, so Plusboard needs your permission " +
            "to notice what you copy in other apps.",
        steps = listOf(
            "Open the Capture tab and tap \"Set up background capture\".",
            "Read what it does and, if you agree, turn on Plusboard in Android's accessibility settings.",
            "If it stops working after an update, turn it off and on again there.",
        ),
        note = "Without it, you can paste a text in the box of the Main screen and send it from there. " +
            "On Android 10 and newer, images copied in other apps are not captured.",
    ),
    PHONE_TO_PHONE(
        title = "Connect two phones",
        intro = "One phone has to be the server.",
        steps = listOf(
            "Connect both phones to the same Wi-Fi.",
            "On the first phone, choose Settings → Server, save, and turn on the switch.",
            "On the second phone, choose Settings → Client, save, and turn on the switch.",
            "On the second phone, tap the first one under Devices.",
        ),
    ),
    WIFI_DIRECT(
        title = "Connect without a shared Wi-Fi",
        intro = "Wi-Fi Direct links two devices with no router. It works with another Android phone or with " +
            "Windows, and it is always encrypted.",
        steps = listOf(
            "Leave Wi-Fi turned on, even if you are not connected to a network.",
            "Scan the certificate QR code of the other device. See \"Encrypt the connection (TLS)\".",
            "Choose Settings → Wi-Fi Direct on this phone, and save. Do the same if the other device is a phone.",
            "Turn on the switch and allow the permission that Android asks for.",
            "Tap the other device under Nearby devices.",
        ),
        note = "On Android 12 and older, location must also be turned on.",
    ),
    STOPS(
        title = "It stops after a while",
        intro = "Many phones close apps in the background to save battery.",
        steps = listOf(
            "In Android's settings, open the battery options of Plusboard and choose Unrestricted.",
            "Keep the Plusboard notification: Android needs it to keep the sync running.",
            "Add the Plusboard tile to the quick settings to turn the sync on again without opening the app.",
        ),
    ),
}
