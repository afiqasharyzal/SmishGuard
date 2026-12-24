package com.smishguard.app.data

// Historical SMS indicator: https://blog.cloudflare.com/2022-07-sms-phishing-attacks/
object Samples {
    const val trainingUrl = "hxxps://cloudflare-okta[.]com"
    val list = listOf(
        "Aiman" to "Hey, are we still on for lunch tomorrow at 1pm?",
        "MAYBANK-ALERT" to "Your account has been suspended. Verify your identity now at http://maybank-secure-login.xyz to avoid permanent closure.",
        "PosLaju" to "Your parcel is on hold due to an unpaid delivery fee of RM2.50. Pay now: http://bit.ly/pos-fee-my",
        "Mum" to "Dinner's ready, come home soon!",
        "PRIZE-CENTER" to "Congratulations! You won RM5,000. Claim your reward within 24 hours: http://claim-prize-now.top",
        "Demo IT" to "Your account has been locked. Verify your login immediately: $trainingUrl",
        "Demo Payroll" to "Salary payment suspended. Confirm your employee account: $trainingUrl",
        "Demo Access" to "Your password expires today. Reset it now: $trainingUrl",
        "Demo Security" to "Unrecognized login detected. Verify your identity: $trainingUrl",
        "Demo VPN" to "Remote access will be suspended. Confirm your password: $trainingUrl",
        "Demo Rewards" to "Claim your employee reward before midnight: $trainingUrl",
        "Demo Support" to "Urgent: verify your account to cancel a device change: $trainingUrl",
        "Demo Mail" to "Mailbox locked. Sign in immediately to restore delivery: $trainingUrl",
        "Farah" to "I booked the library study room for Thursday at 3 pm.",
        "Daniel" to "Training is cancelled because of the rain. See you next week!",
    )
}
