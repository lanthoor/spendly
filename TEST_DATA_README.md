# Test Data Generator for Spendly

`test-input.py` fills the app on an Android emulator with realistic data: 130 transactions a month, 100 written straight to the database and 30 sent as bank SMS.

It adds to the data that is already there. It works on emulators only and refuses real phones.

## Setup

You need Python 3.9 or later, a running emulator and a debug build of the app on it.

The script talks to the emulator through the [adbutils](https://pypi.org/project/adbutils/) package. Install it in its own environment:

```bash
python -m venv .venv
.venv/Scripts/python -m pip install adbutils==2.12.0   # Windows
.venv/bin/python -m pip install adbutils==2.12.0       # macOS and Linux
```

`.venv` is not ignored by git, so keep it out of your commits or create it outside the project.

The script uses the Android SDK's own `adb`. It looks in `ANDROID_HOME` and the usual folders. To use another one, set `ADBUTILS_ADB_PATH`.

You don't need a rooted emulator, and the emulator's clock is not changed. For the SMS part, turn on reading bank SMS in the app's Settings and allow the SMS permission. The script tells you if it's off, and never turns it on itself.

## Usage

```
python test-input.py [options]

  --months N          Number of months to generate (default: 6)
  --end-date DATE     Last date to use (YYYY-MM-DD, default: now)
  --variation N       How much spending varies by month, 0.0-1.0 (default: 0.3)
  --serial SERIAL     Emulator to use (default: the only one running)
  --sms-only          Only send SMS
  --db-only           Only write to the database
  --dry-run           Generate data without touching an emulator
  --output FILE       Save the generated data to a JSON file
```

```bash
# See what would be generated
python test-input.py --dry-run --months 1 --output preview.json

# One month, on a chosen emulator
python test-input.py --months 1 --serial emulator-5554

# January 2023 to December 2025, database only
python test-input.py --months 36 --end-date 2025-12-31 --db-only
```

## What it generates

| Months | Database | SMS | Total |
|---|---|---|---|
| 1 | 100 | 30 | 130 |
| 6 (default) | 600 | 180 | 780 |
| 12 | 1,200 | 360 | 1,560 |

- **Database:** 90% expenses and 10% income, spread over the month and over three accounts: the default account (50%), Credit Card (30%) and Debit Card (20%). The two cards are created if they don't exist.
- **SMS:** 85% expenses and 15% income, on 4 random days a month.
- Nothing is dated after the end date.

At the end, the script reads the numbers back from the app's database and prints them. The app may read slightly fewer SMS than were sent: it doesn't recognise "Paytm payment of ...", and it skips messages it takes for duplicates.

One month takes about 45 seconds. More months add about 10 seconds of SMS each.

## How your data is protected

Before writing, the script stops the app and copies its database to `logs/test-input-backups/<date and time>/before/`. The new rows are added to a copy on your computer and checked. Only then is the database replaced. If that fails, the backup is put back.

SMS stay in the emulator's inbox. Restoring a database doesn't remove them.

## Data Distribution

### Expense Categories (by frequency)
- Food (20%) - Swiggy, Zomato, McDonald's, etc.
- Shopping (18%) - Amazon, Flipkart, Myntra, etc.
- Groceries (15%) - BigBasket, DMart, etc.
- Travel (12%) - Uber, Ola, IRCTC, etc.
- Utilities (8%) - Electricity, Internet, Mobile recharges
- Media (7%) - Netflix, Spotify, BookMyShow, etc.
- Healthcare (5%) - Apollo Pharmacy, hospitals, etc.
- Services (5%) - Urban Company, salons, gym, etc.
- Rent (3%) - Monthly fixed payments
- Education (3%) - School fees, courses, etc.
- Gifts (2%) - Birthday, festival gifts, etc.
- Investments (2%) - Stocks, mutual funds, insurance

### Income Categories
- Salary (60%) - Monthly salary credits
- Freelance (20%) - Project payments
- Bonus (10%) - Performance, festival bonuses
- Refund (5%) - Cashbacks, returns
- Interest (3%) - Bank interest
- Business (2%) - Business revenue

### SMS Banks
- HDFC Bank (35%) - Most realistic formats
- ICICI Bank (25%)
- SBI (15%)
- PhonePe (5%)
- PayTM (5%)
- Google Pay (5%)
- Axis Bank (5%)
- Kotak Bank (5%)

### Spending Pattern Variation

The `--variation` parameter controls how much spending patterns vary month-to-month:

- **0.0** (0%): Perfectly consistent spending every month
- **0.3** (30%, default): Realistic variation - some months spend more on food, others on shopping
- **0.5** (50%): High variation - spending varies significantly month to month
- **1.0** (100%): Maximum randomness - very unpredictable spending

Example: With base Food spending at 20% and variation 0.3:
- Month 1: Food might be 14% (20% - 30% of 20%)
- Month 2: Food might be 26% (20% + 30% of 20%)
- Month 3: Food might be 18%

This creates realistic data where spending habits change over time.

## Troubleshooting

- **"No emulator is running":** start one from Android Studio.
- **"Several emulators are running":** choose one with `--serial`.
- **"Install a debug build":** run `./gradlew installDebug`.
- **"The app has no database yet":** open Spendly once on the emulator.
- **"Reading bank SMS is off":** turn it on in Spendly's Settings.
- **"The emulator's console token is missing":** start the emulator once from Android Studio.

## Files

- `data/merchants.json`: shops and descriptions for each category
- `data/sms_templates.json`: SMS formats of 8 banks and payment apps
