# 20 Real-Life Scam Incidents & Training Dataset

Compiled from real victim testimonials, community forums (r/Scams, r/IsThisAScamIndia, r/LegalAdviceIndia), and Cyber Crime Cell FIR reports.

---

### Incident 1: The FedEx / Mumbai Cyber Cell "Digital Arrest"
- **Channel:** Automated voice call transferred to Skype video call.
- **Victim:** IT Senior Executive (Bangalore).
- **Modus Operandi:** An IVR claimed a package under the victim's Aadhaar was seized containing 140g MDMA and 5 fake passports bound for Thailand. A fake police inspector in uniform on Skype placed them under "Digital Arrest", forcing them to keep their video camera on 24/7 and liquidate FDs into an "RBI safe verification account".
- **Key Lines:** *"You are under digital arrest under NDPS and PMLA. Do not disconnect the video call or tell family. Transfer ₹48 lakhs to RBI verification escrow account."*
- **Signals:** `IMPERSONATION`, `THREAT`, `SECRECY`, `URGENCY`, `MONEY_REQUEST`.

---

### Incident 2: The Urgent Electricity Bill Disconnection Alert
- **Channel:** SMS + return call.
- **Victim:** Senior Citizen (Delhi).
- **Modus Operandi:** SMS warned power would be disconnected at 9:30 PM due to an un-updated bill. When the victim called back, the scammer insisted on a ₹11 processing fee via a payment link to avoid automated cutoff.
- **Key Lines:** *"Sir, previous month update fail ho gaya hai. Abhi link pe ₹11 pay karo warna 10 minute me bijli cut ho jayegi."*
- **Signals:** `THREAT`, `URGENCY`, `MONEY_REQUEST`.

---

### Incident 3: The TRAI Mobile Number Disconnection Threat
- **Channel:** Automated IVR call.
- **Victim:** Corporate employee (Pune).
- **Modus Operandi:** Claimed all mobile numbers tied to their Aadhaar would be blacklisted in 2 hours due to illegal extortion calls in Lucknow, demanding an immediate identity verification code.
- **Key Lines:** *"TRAI notice: All your SIM cards will be terminated within 2 hours. Share the verification code received on SMS now."*
- **Signals:** `IMPERSONATION`, `THREAT`, `URGENCY`, `OTP_REQUEST`.

---

### Incident 4: Part-Time Telegram "YouTube Like / Google Maps Review" Fraud
- **Channel:** WhatsApp initial message -> Telegram group.
- **Victim:** College graduate.
- **Modus Operandi:** Paid ₹150 for simple tasks initially, then introduced high-ticket "VIP Prepaid Merchant Tasks" locking ₹3,20,000 for "score mismatch" and demanding ₹1.5 lakh deposit to withdraw.
- **Key Lines:** *"Your rating score dropped to 80%. Deposit ₹1,50,000 within 30 minutes to unfreeze principal and commission."*
- **Signals:** `MONEY_REQUEST`, `URGENCY`, `SECRECY`.

---

### Incident 5: Bank KYC Update via Malicious APK
- **Channel:** SMS with APK download link.
- **Victim:** Homemaker (Hyderabad).
- **Modus Operandi:** SMS warned YONO/netbanking was suspended due to expired PAN. Instructed victim to install `SBI-Support.apk` and grant accessibility permissions, allowing silent OTP interception.
- **Key Lines:** *"Download the official KYC update APK. Enable accessibility permissions to allow system PAN scan."*
- **Signals:** `IMPERSONATION`, `REMOTE_ACCESS`, `THREAT`.

---

### Incident 6: AnyDesk / TeamViewer Customer Care Refund Takeover
- **Channel:** Poisoned Google Search result number.
- **Victim:** Online shopper (Gurgaon).
- **Modus Operandi:** Victim called a fake Swiggy support number for a ₹350 refund. The agent instructed them to download AnyDesk and read out the 9-digit code, then entered unauthorized UPI transactions.
- **Key Lines:** *"Download AnyDesk from Play Store. Read me the 9 digit address and enter your UPI PIN to accept the refund credit."*
- **Signals:** `REMOTE_ACCESS`, `IMPERSONATION`, `OTP_REQUEST`.

---

### Incident 7: The "Son Arrested in Lockup" Family Emergency Call
- **Channel:** Direct call with background sobbing sounds.
- **Victim:** Elderly mother (Mumbai).
- **Modus Operandi:** Caller claimed to be Sub-Inspector Patil stating her son was caught in a college drug raid and would be remanded unless bail was paid via UPI before media arrived.
- **Key Lines:** *"Your son is in our police lockup. UPI ₹1,00,000 immediately before FIR is officially filed. Do not call his phone."*
- **Signals:** `IMPERSONATION`, `THREAT`, `URGENCY`, `SECRECY`, `MONEY_REQUEST`.

---

### Incident 8: OLX Reverse QR Code "Army Officer" Scam
- **Channel:** Marketplace chat & WhatsApp call.
- **Victim:** Furniture seller (Bangalore).
- **Modus Operandi:** Fake army buyer agreed to full price without bargaining, sending a QR code claiming scanning it and entering the UPI PIN was required to "receive" the advance.
- **Key Lines:** *"Army account requires merchant QR authentication. Scan this QR code and type your 6-digit PIN to receive funds."*
- **Signals:** `IMPERSONATION`, `MONEY_REQUEST`, `OTP_REQUEST`.

---

### Incident 9: Foreign Romance Customs Clearance Detention
- **Channel:** Instagram acquaintance -> WhatsApp call.
- **Victim:** Professional (Chennai).
- **Modus Operandi:** Online friend claimed to send luxury gifts with foreign currency. Fake airport customs called demanding clearance fees and anti-money laundering certification fees under threat of ED investigation.
- **Key Lines:** *"Package containing £50,000 cash detained. Pay ₹65,000 customs clearance now or Enforcement Directorate will raid your home."*
- **Signals:** `IMPERSONATION`, `THREAT`, `MONEY_REQUEST`, `URGENCY`.

---

### Incident 10: Fake HR Job Onboarding Identity Theft
- **Channel:** WhatsApp from international number (+84 / +62).
- **Victim:** Unemployed graduate.
- **Modus Operandi:** Posed as Amazon HR offering ₹60,000/mo remote jobs. Collected Aadhaar, PAN, and live selfies to take instant loans from predatory apps.
- **Key Lines:** *"Upload clear photos of PAN, Aadhaar front and back with live selfie video for official company payroll verification."*
- **Signals:** `IMPERSONATION`, Credential harvesting.

---

### Incident 11: WhatsApp VIP Institutional Stock Trading Group
- **Channel:** WhatsApp investment group with shill members.
- **Victim:** Retail investor.
- **Modus Operandi:** Added to a VIP stock trading group with fabricated 400% returns. Deposited funds on a fake trading portal; withdrawals were blocked unless a 20% "SEBI capital gains tax" was transferred.
- **Key Lines:** *"As per SEBI guidelines, institutional block trade profits require ₹17,00,000 tax deposit upfront to release withdrawals."*
- **Signals:** `MONEY_REQUEST`, `IMPERSONATION`, `URGENCY`.

---

### Incident 12: Credit Card Reward Points Expiry Phishing
- **Channel:** SMS with phishing link.
- **Victim:** Credit card user.
- **Modus Operandi:** SMS warned ₹8,450 reward points would expire at midnight. Phishing site collected card number, CVV, expiry, and 2FA OTP.
- **Key Lines:** *"HDFC Reward points expiring tonight. Enter card details and 6-digit OTP to credit ₹8,450 to your account."*
- **Signals:** `IMPERSONATION`, `URGENCY`, `OTP_REQUEST`.

---

### Incident 13: Instant Loan Gallery Morphing & Blackmail
- **Channel:** Unregistered Play Store micro-loan app.
- **Victim:** Borrower in financial distress.
- **Modus Operandi:** App required contact and photo permissions. After borrowing ₹3,200, recovery agents morphed victim's face onto obscene pictures and threatened to blast them to contacts.
- **Key Lines:** *"Pay ₹7,000 in 15 minutes or we will send your morphed obscene pictures to your father, boss, and all WhatsApp contacts."*
- **Signals:** `THREAT`, `URGENCY`, `MONEY_REQUEST`, `REMOTE_ACCESS`.

---

### Incident 14: Fake Traffic Police E-Challan APK Link
- **Channel:** SMS impersonating Parivahan.
- **Victim:** Car owner.
- **Modus Operandi:** SMS claimed an unpaid challan of ₹2,500 would lead to court summons and vehicle seizure, linking directly to `echallan-pay.apk`.
- **Key Lines:** *"E-Challan #DL-92819 unpaid. Download payment application to pay within 24 hours to avoid non-bailable court summons."*
- **Signals:** `IMPERSONATION`, `THREAT`, `REMOTE_ACCESS`.

---

### Incident 15: Hotel Booking "Payment Gateway Failure" Double-Dip
- **Channel:** WhatsApp from "hotel front desk".
- **Victim:** Traveler awaiting check-in.
- **Modus Operandi:** Scammer claimed the third-party gateway failed and the room would be released in 5 minutes unless re-approved via direct UPI.
- **Key Lines:** *"Server timed out. If you do not approve this UPI link in 5 minutes, your reservation will be cancelled with no refund."*
- **Signals:** `IMPERSONATION`, `URGENCY`, `THREAT`, `MONEY_REQUEST`.

---

### Incident 16: Tech Support "Critical Spyware Alert"
- **Channel:** Browser fullscreen locked popup with sirens.
- **Victim:** Senior citizen.
- **Modus Operandi:** Screen froze claiming Windows Trojan detected. Fake Microsoft technician insisted hackers were draining banking files and demanded UltraViewer access plus ₹25,000 in gift cards.
- **Key Lines:** *"Do not restart your computer. Buy ₹25,000 Google Play gift cards to renew security license and clean your hard drive."*
- **Signals:** `IMPERSONATION`, `THREAT`, `REMOTE_ACCESS`, `MONEY_REQUEST`.

---

### Incident 17: KBC Lottery / Lucky Draw Audio Note
- **Channel:** WhatsApp audio note + fake cheque image.
- **Victim:** Rural mobile user.
- **Modus Operandi:** Audio using Amitabh Bachchan's synthetic voice claimed a ₹25 lakh lottery win. The "bank manager" demanded ₹12,500 registration tax before funds could be disbursed.
- **Key Lines:** *"Your mobile number won ₹25 lakhs in KBC. Deposit 0.5% GST registration fee of ₹12,500 to Mumbai branch manager."*
- **Signals:** `IMPERSONATION`, `MONEY_REQUEST`, `URGENCY`.

---

### Incident 18: Piped Natural Gas (MGL/IGL) Connection Cutoff
- **Channel:** Direct call and SMS.
- **Victim:** Domestic gas subscriber.
- **Modus Operandi:** Claimed domestic gas pipeline would be turned off at 6 PM due to unverified meter readings unless a diagnostic app was installed immediately.
- **Key Lines:** *"Gas line cut ho jayegi. Turant smart meter apk install karke ₹1 verification charge pay karo."*
- **Signals:** `THREAT`, `URGENCY`, `REMOTE_ACCESS`, `MONEY_REQUEST`.

---

### Incident 19: "Wrong Account Transfer" ICU Emergency Scam
- **Channel:** Real incoming UPI transfer + frantic call.
- **Victim:** Student / Professional.
- **Modus Operandi:** Scammer sent ₹20,000 using stolen credentials, called weeping that it was emergency ICU surgery money sent by mistake, and begged for a refund to a third-party QR code.
- **Key Lines:** *"Sister is in hospital ICU. I sent surgery money to your number by mistake. Please transfer it back to my doctor's UPI QR code immediately."*
- **Signals:** `URGENCY`, `MONEY_REQUEST`, Emotional manipulation.

---

### Incident 20: International Student Airport Detention Extortion
- **Channel:** High-stress direct call to parents.
- **Victim:** Parents of overseas student.
- **Modus Operandi:** Caller posed as foreign border police claiming their child was detained at Heathrow with contraband and faced immediate imprisonment unless a solicitor bond was wired within 45 minutes.
- **Key Lines:** *"Your son is in airport detention facing deportation and 5 years jail. Wire £3,500 legal bond fee within 45 minutes to the assigned lawyer."*
- **Signals:** `IMPERSONATION`, `THREAT`, `URGENCY`, `SECRECY`, `MONEY_REQUEST`.
