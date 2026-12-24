#!/usr/bin/env python3
"""
Test data generator for the Spendly app.

Makes 130 transactions a month: 100 written straight to the app's database and 30 sent as bank SMS,
which the app reads the way it reads real ones. The bank SMS land on 4 random days of each month.

Works on a running Android emulator only, never on a phone, and needs a debug build of the app.
Needs the adbutils package (see TEST_DATA_README.md). --dry-run needs neither.

How it works:
- Database: the app is stopped, its database is copied to this computer, changed and checked here, and
  copied back. A backup is kept under logs/test-input-backups/, and is put back if anything fails.
- SMS: sent through the emulator's own console. The app takes the date from the message text, so the
  emulator's clock is left alone and no root access is needed.
"""

import argparse
import calendar
import hashlib
import json
import os
import random
import shutil
import socket
import sqlite3
import sys
import time
from collections import namedtuple
from contextlib import closing
from datetime import datetime, timedelta
from pathlib import Path

# =============== CONFIGURATION ===============

APP = "dev.lanthoor.spendly"
APP_ACTIVITY = ".MainActivity"
DATABASE = "databases/spendly_database"
SETTINGS = "files/datastore/settings.preferences_pb"
SMS_SETTING = b"sms_auto_detection"
SMS_PERMISSIONS = ("android.permission.RECEIVE_SMS", "android.permission.READ_SMS")

PROJECT_DIR = Path(__file__).resolve().parent
DATA_DIR = PROJECT_DIR / "data"
BACKUP_DIR = PROJECT_DIR / "logs" / "test-input-backups"

SMS_PER_MONTH = 30
DB_PER_MONTH = 100
DAYS_PER_MONTH = 4  # Spread SMS across 4 random days per month
EARLIEST_HOUR = 8


class ScriptError(Exception):
    """A problem to explain to whoever runs the script, without a stack trace."""

# Base category distributions (will be randomized per month)
BASE_EXPENSE_CATEGORY_WEIGHTS = {
    1: 0.20,   # Food: 20%
    6: 0.18,   # Shopping: 18%
    12: 0.15,  # Groceries: 15%
    2: 0.12,   # Travel: 12%
    4: 0.08,   # Utilities: 8%
    7: 0.07,   # Media: 7%
    8: 0.05,   # Healthcare: 5%
    5: 0.05,   # Services: 5%
    3: 0.03,   # Rent: 3%
    10: 0.03,  # Education: 3%
    9: 0.02,   # Gifts: 2%
    11: 0.02,  # Investments: 2%
}

# Base income category distribution (will be randomized per month)
BASE_INCOME_CATEGORY_WEIGHTS = {
    101: 0.60,  # Salary: 60%
    102: 0.20,  # Freelance: 20%
    109: 0.10,  # Bonus: 10%
    108: 0.05,  # Refund: 5%
    106: 0.03,  # Interest: 3%
    103: 0.02,  # Business: 2%
}

# Amount ranges in rupees (will be converted to paise)
AMOUNT_RANGES = {
    1: (50, 1500),        # Food
    2: (30, 5000),        # Travel
    3: (8000, 25000),     # Rent
    4: (200, 3000),       # Utilities
    5: (300, 2000),       # Services
    6: (200, 20000),      # Shopping
    7: (99, 799),         # Media
    8: (100, 5000),       # Healthcare
    9: (500, 10000),      # Gifts
    10: (1000, 15000),    # Education
    11: (1000, 50000),    # Investments
    12: (100, 5000),      # Groceries
    13: (50, 2000),       # Others
    101: (45000, 60000),  # Salary
    102: (5000, 50000),   # Freelance
    103: (10000, 100000), # Business
    106: (100, 2000),     # Interest
    108: (100, 5000),     # Refund
    109: (5000, 50000),   # Bonus
}

# Account distribution
ACCOUNT_DISTRIBUTION = {
    "MY_ACCOUNT": 0.50,
    "CREDIT_CARD": 0.30,
    "DEBIT_CARD": 0.20,
}

# =============== DATA LOADING ===============

def load_merchants():
    """Load merchant data from JSON file"""
    with open(DATA_DIR / "merchants.json", "r", encoding="utf-8") as f:
        return json.load(f)

def load_sms_templates():
    """Load SMS templates from JSON file"""
    with open(DATA_DIR / "sms_templates.json", "r", encoding="utf-8") as f:
        return json.load(f)

MERCHANTS_DATA = load_merchants()
SMS_TEMPLATES_DATA = load_sms_templates()

# =============== UTILITY FUNCTIONS ===============

def format_amount_for_sms(amount_in_paise):
    """Format amount in Indian currency format for SMS (e.g., 1,234.50)"""
    amount_in_rupees = amount_in_paise / 100.0
    # Indian number formatting
    amount_str = f"{amount_in_rupees:,.2f}"
    return amount_str

def generate_random_amount(category_id):
    """Generate random amount in paise for given category"""
    min_amt, max_amt = AMOUNT_RANGES.get(category_id, (100, 5000))
    amount_in_rupees = random.randint(min_amt, max_amt)
    return amount_in_rupees * 100  # Convert to paise

def generate_random_account(account_ids):
    """Select random account based on distribution"""
    account_type = random.choices(
        list(ACCOUNT_DISTRIBUTION.keys()),
        weights=list(ACCOUNT_DISTRIBUTION.values())
    )[0]

    # Map to actual account ID
    account_id_map = {
        "MY_ACCOUNT": account_ids["MY_ACCOUNT"],
        "CREDIT_CARD": account_ids["CREDIT_CARD"],
        "DEBIT_CARD": account_ids["DEBIT_CARD"],
    }
    return account_id_map[account_type]

def generate_merchant(category_id, is_income=False):
    """Get random merchant for given category"""
    if is_income:
        category_data = MERCHANTS_DATA["income_categories"].get(str(category_id), {})
        merchants = category_data.get("sources", ["Payment"])
    else:
        category_data = MERCHANTS_DATA["expense_categories"].get(str(category_id), {})
        merchants = category_data.get("merchants", ["Purchase"])

    return random.choice(merchants)

def generate_description(category_id, merchant, is_income=False):
    """Generate description for transaction"""
    if is_income:
        category_data = MERCHANTS_DATA["income_categories"].get(str(category_id), {})
        descriptions = category_data.get("descriptions", [merchant])
    else:
        category_data = MERCHANTS_DATA["expense_categories"].get(str(category_id), {})
        descriptions = category_data.get("descriptions", [merchant])

    return random.choice(descriptions)

def month_limit(year, month, end):
    """The last moment of a month that may be used, never after the end date"""
    last_day = calendar.monthrange(year, month)[1]
    return min(datetime(year, month, last_day, 23, 59, 59), end)

def is_near(moment, others, seconds):
    return any(abs((moment - other).total_seconds()) < seconds for other in others)

def random_moment(start, limit):
    """Random time between start and limit, during the day where possible"""
    seconds = max(0, int((limit - start).total_seconds()))
    for _ in range(50):
        moment = start + timedelta(seconds=random.randint(0, seconds))
        if moment.hour >= EARLIEST_HOUR:
            return moment
    return start + timedelta(seconds=random.randint(0, seconds))

def random_spaced_moment(start, limit, existing, gap_seconds):
    """Like random_moment, but away from the moments already used, if there is room"""
    for _ in range(10):
        moment = random_moment(start, limit)
        if not is_near(moment, existing, gap_seconds):
            return moment
    return random_moment(start, limit)

def generate_random_days(limit, num_days):
    """Random days of the month, up to the limit"""
    return sorted(random.sample(range(1, limit.day + 1), min(num_days, limit.day)))

def format_date_for_sms(dt, bank_key):
    """Format date based on bank requirements: 13Dec24 for SBI, 13-Dec-24 for the others"""
    day, month, year = f"{dt.day:02d}", calendar.month_abbr[dt.month], f"{dt.year % 100:02d}"
    return f"{day}{month}{year}" if bank_key == "SBIPSG" else f"{day}-{month}-{year}"

def generate_reference_number():
    """Generate random UPI reference number"""
    return f"{random.randint(100000000000, 999999999999)}"

def generate_balance():
    """Generate random account balance for SMS"""
    return f"{random.randint(10000, 150000):,.2f}"

def generate_month_list(months_back, end):
    """(year, month) pairs ending with the end date's month, oldest first"""
    last = end.year * 12 + end.month - 1
    return [(index // 12, index % 12 + 1) for index in range(last - months_back + 1, last + 1)]

def randomize_category_distribution(base_weights, total_count, variation):
    """
    Generate randomized category distribution based on base weights
    variation: 0.0-1.0, how much to vary from base (0.3 = ±30%)
    """
    distribution = {}

    # Add random variation to each weight
    varied_weights = {}
    for cat_id, base_weight in base_weights.items():
        # Random variation: ±variation% of base weight
        var_amount = base_weight * variation * (random.random() * 2 - 1)
        varied_weight = max(0.01, base_weight + var_amount)  # Ensure at least 1%
        varied_weights[cat_id] = varied_weight

    # Normalize weights to sum to 1.0
    total_weight = sum(varied_weights.values())
    normalized_weights = {k: v / total_weight for k, v in varied_weights.items()}

    # Convert to counts
    for cat_id, weight in normalized_weights.items():
        distribution[cat_id] = int(total_count * weight)

    # Adjust for rounding errors to ensure exact total
    actual_total = sum(distribution.values())
    diff = total_count - actual_total

    if diff > 0:
        # Add remaining to random categories
        for _ in range(diff):
            cat_id = random.choice(list(distribution.keys()))
            distribution[cat_id] += 1
    elif diff < 0:
        # Remove excess from random categories
        for _ in range(abs(diff)):
            cat_id = random.choice([k for k, v in distribution.items() if v > 1])
            distribution[cat_id] -= 1

    return distribution

# =============== SMS GENERATION ===============

def generate_sms_message(bank_key, is_expense, amount_in_paise, merchant, date, account_hint, balance, source=None):
    """Generate SMS message based on bank and transaction type"""
    bank_data = SMS_TEMPLATES_DATA["banks"][bank_key]

    # Select template
    templates = bank_data["expense_templates"] if is_expense else bank_data["income_templates"]
    template = random.choice(templates)

    # Format amount
    amount_str = format_amount_for_sms(amount_in_paise)

    # Format date
    date_str = format_date_for_sms(date, bank_key)
    date_nosep = format_date_for_sms(date, "SBIPSG")

    # Generate description
    description = merchant if is_expense else (source if source else merchant)

    # Generate reference for UPI
    ref = generate_reference_number()

    # Format message
    message = template.format(
        amount=amount_str,
        merchant=merchant,
        date=date_str,
        date_nosep=date_nosep,
        account=account_hint,
        balance=balance,
        description=description,
        source=source if source else merchant,
        ref=ref
    )

    # Select random sender variant
    senders = SMS_TEMPLATES_DATA["senders"][bank_key]
    sender = random.choice(senders)

    return sender, message

Sms = namedtuple("Sms", "sender message timestamp")

def generate_sms_transactions(year, month, count, days_per_month, variation, end):
    """Generate the SMS of a month, oldest first"""
    limit = month_limit(year, month, end)
    selected_days = generate_random_days(limit, days_per_month)

    # Distribute count across days
    sms_per_day = count // len(selected_days)
    remainder = count % len(selected_days)

    messages = []

    # Calculate expense/income split (85% expense, 15% income)
    expense_count = int(count * 0.85)
    income_count = count - expense_count

    # Generate randomized distributions for this month
    expense_distribution = randomize_category_distribution(
        BASE_EXPENSE_CATEGORY_WEIGHTS, expense_count, variation
    )
    income_distribution = randomize_category_distribution(
        BASE_INCOME_CATEGORY_WEIGHTS, income_count, variation
    )

    # Get bank distribution
    banks = list(SMS_TEMPLATES_DATA["banks"].keys())
    weights = [SMS_TEMPLATES_DATA["banks"][b]["weight"] for b in banks]

    # Generate all transactions first
    all_transactions = []

    # Generate expenses
    for _ in range(expense_count):
        bank_key = random.choices(banks, weights=weights)[0]
        category_id = random.choices(
            list(expense_distribution.keys()),
            weights=list(expense_distribution.values())
        )[0]

        amount = generate_random_amount(category_id)
        merchant = generate_merchant(category_id, is_income=False)

        account_patterns = SMS_TEMPLATES_DATA["banks"][bank_key]["account_patterns"]
        account_hint = random.choice(account_patterns) if account_patterns else "1234"
        balance = generate_balance()

        all_transactions.append({
            "type": "expense",
            "bank_key": bank_key,
            "category_id": category_id,
            "amount": amount,
            "merchant": merchant,
            "account_hint": account_hint,
            "balance": balance,
        })

    # Generate income
    for _ in range(income_count):
        bank_key = random.choices(banks, weights=weights)[0]
        category_id = random.choices(
            list(income_distribution.keys()),
            weights=list(income_distribution.values())
        )[0]

        amount = generate_random_amount(category_id)
        source = generate_merchant(category_id, is_income=True)

        account_patterns = SMS_TEMPLATES_DATA["banks"][bank_key]["account_patterns"]
        account_hint = random.choice(account_patterns) if account_patterns else "1234"
        balance = generate_balance()

        all_transactions.append({
            "type": "income",
            "bank_key": bank_key,
            "category_id": category_id,
            "amount": amount,
            "merchant": source,
            "source": source,
            "account_hint": account_hint,
            "balance": balance,
        })

    # Shuffle transactions
    random.shuffle(all_transactions)

    # Distribute transactions across selected days
    txn_index = 0
    for day_idx, day in enumerate(selected_days):
        # Calculate how many SMS for this day
        day_count = sms_per_day + (1 if day_idx < remainder else 0)

        day_start = datetime(year, month, day)
        day_limit = min(day_start.replace(hour=23, minute=59, second=59), limit)
        existing_times = []

        for _ in range(day_count):
            if txn_index >= len(all_transactions):
                break

            txn = all_transactions[txn_index]
            txn_index += 1

            # Generate time for this transaction
            date = random_spaced_moment(day_start, day_limit, existing_times, 120)
            existing_times.append(date)

            # Generate SMS
            if txn["type"] == "expense":
                sender, message = generate_sms_message(
                    txn["bank_key"], True, txn["amount"], txn["merchant"],
                    date, txn["account_hint"], txn["balance"]
                )
            else:
                sender, message = generate_sms_message(
                    txn["bank_key"], False, txn["amount"], txn["merchant"],
                    date, txn["account_hint"], txn["balance"], source=txn["source"]
                )

            messages.append(Sms(sender, message, int(date.timestamp() * 1000)))

    return sorted(messages, key=lambda sms: sms.timestamp)

# =============== DATABASE TRANSACTION GENERATION ===============

# Must match the names in the app's IncomeSource enum
INCOME_SOURCES = {
    101: "SALARY", 102: "FREELANCE", 103: "BUSINESS", 106: "INTEREST", 108: "REFUND", 109: "BONUS",
}

def generate_db_transactions(year, month, count, account_ids, variation, end):
    """Generate database transactions for a month"""
    start, limit = datetime(year, month, 1), month_limit(year, month, end)
    transactions = []
    existing_dates = []

    # Calculate expense/income split (90% expense, 10% income)
    expense_count = int(count * 0.90)
    income_count = count - expense_count

    # Generate randomized distributions for this month
    expense_distribution = randomize_category_distribution(
        BASE_EXPENSE_CATEGORY_WEIGHTS, expense_count, variation
    )
    income_distribution = randomize_category_distribution(
        BASE_INCOME_CATEGORY_WEIGHTS, income_count, variation
    )

    # Generate expenses
    for _ in range(expense_count):
        # Select category weighted by randomized distribution
        category_id = random.choices(
            list(expense_distribution.keys()),
            weights=list(expense_distribution.values())
        )[0]

        # Generate details
        amount = generate_random_amount(category_id)
        merchant = generate_merchant(category_id, is_income=False)
        description = generate_description(category_id, merchant, is_income=False)
        date = random_spaced_moment(start, limit, existing_dates, 300)
        existing_dates.append(date)
        account_id = generate_random_account(account_ids)

        timestamp_ms = int(date.timestamp() * 1000)
        created_at = int(time.time() * 1000)

        transactions.append({
            "type": "expense",
            "amount": amount,
            "category_id": category_id,
            "date": timestamp_ms,
            "description": description,
            "account_id": account_id,
            "created_at": created_at,
            "modified_at": created_at,
        })

    # Generate income
    for _ in range(income_count):
        # Select income category weighted by randomized distribution
        category_id = random.choices(
            list(income_distribution.keys()),
            weights=list(income_distribution.values())
        )[0]

        # Generate details
        amount = generate_random_amount(category_id)
        source = generate_merchant(category_id, is_income=True)
        description = generate_description(category_id, source, is_income=True)
        date = random_spaced_moment(start, limit, existing_dates, 300)
        existing_dates.append(date)
        account_id = generate_random_account(account_ids)

        timestamp_ms = int(date.timestamp() * 1000)
        created_at = int(time.time() * 1000)

        transactions.append({
            "type": "income",
            "amount": amount,
            "category_id": category_id,
            "source": INCOME_SOURCES.get(category_id, "OTHER"),
            "date": timestamp_ms,
            "description": description,
            "account_id": account_id,
            "created_at": created_at,
            "modified_at": created_at,
        })

    # Sort by timestamp
    transactions.sort(key=lambda x: x["date"])

    return transactions

# =============== EMULATOR ===============

def find_adb():
    """The Android SDK's own adb, so that only one version of its server runs"""
    if os.environ.get("ADBUTILS_ADB_PATH"):
        return
    name = "adb.exe" if os.name == "nt" else "adb"
    roots = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    if os.environ.get("LOCALAPPDATA"):
        roots.append(Path(os.environ["LOCALAPPDATA"]) / "Android" / "Sdk")
    roots += [Path.home() / "Library" / "Android" / "sdk", Path.home() / "Android" / "Sdk"]
    for root in filter(None, roots):
        adb = Path(root) / "platform-tools" / name
        if adb.is_file():
            os.environ["ADBUTILS_ADB_PATH"] = str(adb)
            return

def connect(serial):
    """The emulator to use. Phones are always refused, because this script changes the app's data."""
    find_adb()
    try:
        import adbutils
    except ImportError:
        raise ScriptError("The adbutils package is missing. TEST_DATA_README.md says how to install it.")

    running = [d.serial for d in adbutils.adb.list() if d.state == "device" and d.serial.startswith("emulator-")]
    if serial is None:
        if not running:
            raise ScriptError("No emulator is running. Start one and try again.")
        if len(running) > 1:
            raise ScriptError(f"Several emulators are running ({', '.join(running)}). Pick one with --serial.")
        serial = running[0]
    elif not serial.startswith("emulator-"):
        raise ScriptError(f"{serial} is not an emulator. This script never changes a real phone.")
    elif serial not in running:
        raise ScriptError(f"{serial} is not running. Running emulators: {', '.join(running) or 'none'}.")

    device = adbutils.adb.device(serial=serial)
    if run(device, ["getprop", "ro.boot.qemu"]).strip() != "1" and run(device, ["getprop", "ro.kernel.qemu"]).strip() != "1":
        raise ScriptError(f"{serial} does not look like an emulator. Nothing was changed.")
    if device.shell2(["run-as", APP, "id"], v2=True).returncode != 0:
        raise ScriptError(f"Install a debug build of {APP} on {serial} first.")
    return device

def run(device, command):
    """Run a command on the emulator and return what it printed. Fails when the command fails."""
    result = device.shell2(command, v2=True)
    if result.returncode != 0:
        raise ScriptError(f"A command failed on the emulator: {result.command}\n{result.stderr or result.stdout}")
    return result.stdout

def read_app_file(device, path):
    """The bytes of a file in the app's private folder, or None when there is no such file"""
    if device.shell2(["run-as", APP, "test", "-f", path], v2=True).returncode != 0:
        return None
    result = device.shell2(["run-as", APP, "cat", path], v2=True, encoding=None)
    if result.returncode != 0:
        raise ScriptError(f"Couldn't read {path} from the app.")
    return result.stdout

def start_app(device):
    device.app_start(APP, APP_ACTIVITY)

# =============== DATABASE ===============

def copy_database(device, folder):
    """Copy the database, with changes that are still in its log, into a folder. Returns its path."""
    folder.mkdir(parents=True, exist_ok=True)
    for suffix in ("", "-wal", "-shm"):
        content = read_app_file(device, DATABASE + suffix)
        if content is not None:
            (folder / ("spendly_database" + suffix)).write_bytes(content)
    path = folder / "spendly_database"
    if not path.is_file():
        raise ScriptError("The app has no database yet. Open Spendly once on the emulator, then try again.")
    return path

def check_database(connection):
    problems = connection.execute("PRAGMA integrity_check").fetchall()
    if problems != [("ok",)]:
        raise ScriptError(f"The database is damaged: {problems[:3]}")
    broken = connection.execute("PRAGMA foreign_key_check").fetchall()
    if broken:
        raise ScriptError(f"{len(broken)} rows point at something that doesn't exist: {broken[:3]}")

def count_rows(connection):
    """Rows as the app sees them: added directly, and read from SMS"""
    counts = {}
    for table in ("expenses", "income"):
        for kind, test in (("direct", "IS NULL"), ("sms", "IS NOT NULL")):
            query = f"SELECT COUNT(*) FROM {table} WHERE sms_body {test}"
            counts[f"{table}_{kind}"] = connection.execute(query).fetchone()[0]
    return counts

def put_database(device, path):
    """Replace the app's database with a finished copy. The app must be stopped."""
    temporary = f"/data/local/tmp/spendly_test_{os.getpid()}"
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    try:
        device.sync.push(path, temporary, 0o644)
        # Writing into the existing file keeps its owner and permissions
        run(device, f"cat {temporary} | run-as {APP} sh -c 'cat > {DATABASE}'")
        run(device, ["run-as", APP, "rm", "-f", DATABASE + "-wal", DATABASE + "-shm"])
        if run(device, ["run-as", APP, "sha256sum", DATABASE]).split()[0] != digest:
            raise ScriptError("The database on the emulator differs from the one that was sent.")
    finally:
        device.shell2(["rm", "-f", temporary], v2=True)

def flatten(path):
    """Move changes from the log into the database file, so that one file holds everything"""
    with closing(sqlite3.connect(path)) as connection:
        busy = connection.execute("PRAGMA wal_checkpoint(TRUNCATE)").fetchone()[0]
        if busy:
            raise ScriptError("The copied database is in use on this computer.")
    for suffix in ("-wal", "-shm"):
        Path(f"{path}{suffix}").unlink(missing_ok=True)

def add_accounts(connection):
    """Create the Credit Card and Debit Card accounts if needed. Returns the ids of all three."""
    now = int(time.time() * 1000)
    for name, color, order in (("Credit Card", -65536, 2), ("Debit Card", -16776961, 3)):
        connection.execute(
            "INSERT OR IGNORE INTO accounts (name, type, icon, color, is_custom, sort_order, created_at, modified_at) "
            "VALUES (?, 'CARD', 'creditcard', ?, 1, ?, ?, ?)",
            (name, color, order, now, now)
        )
    ids = dict(connection.execute("SELECT name, id FROM accounts"))
    return {
        "MY_ACCOUNT": 1,  # The app's default account, which can be renamed but not deleted
        "CREDIT_CARD": ids["Credit Card"],
        "DEBIT_CARD": ids["Debit Card"],
    }

def insert_transactions(connection, transactions):
    for txn in transactions:
        values = [txn[key] for key in ("amount", "category_id", "date", "description", "account_id", "created_at", "modified_at")]
        if txn["type"] == "expense":
            connection.execute(
                "INSERT INTO expenses (amount, category_id, date, description, account_id, created_at, modified_at) "
                "VALUES (?, ?, ?, ?, ?, ?, ?)", values
            )
        else:
            connection.execute(
                "INSERT INTO income (amount, category_id, date, description, account_id, created_at, modified_at, "
                "source, is_recurring) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)", values + [txn["source"]]
            )

def write_to_database(device, make_transactions):
    """Add transactions to the app's database, all or none. Returns the transactions."""
    folder = BACKUP_DIR / datetime.now().strftime("%Y%m%d-%H%M%S")
    device.app_stop(APP)
    backup = copy_database(device, folder / "before")
    print(f"   Backup: {backup.parent}")
    shutil.copytree(folder / "before", folder / "work")
    work = folder / "work" / backup.name

    with closing(sqlite3.connect(work)) as connection:
        connection.execute("PRAGMA foreign_keys = ON")
        check_database(connection)
        with connection:
            transactions = make_transactions(add_accounts(connection))
            insert_transactions(connection, transactions)
        check_database(connection)
    flatten(work)
    # From here on the backup is one file too, ready to be put back
    flatten(backup)

    try:
        put_database(device, work)
    except BaseException:
        put_database(device, backup)
        print("❌ Copying to the emulator failed, so the backup was put back. The app has its old data.")
        raise
    shutil.rmtree(folder / "work")
    return transactions

def read_counts(device):
    """Counts read back from the emulator, not worked out from what was sent"""
    folder = BACKUP_DIR / f"check-{os.getpid()}"
    try:
        with closing(sqlite3.connect(copy_database(device, folder))) as connection:
            check_database(connection)
            return count_rows(connection)
    finally:
        shutil.rmtree(folder, ignore_errors=True)

# =============== SMS SENDING ===============

class EmulatorConsole:
    """The emulator's own text console. It listens on this computer only."""

    def __init__(self, serial):
        port = int(serial.removeprefix("emulator-"))
        self._socket = socket.create_connection(("127.0.0.1", port), timeout=15)
        self._lines = self._socket.makefile("r", encoding="utf-8", newline="\n")

    def __enter__(self):
        try:
            self._answer()
            token = Path.home() / ".emulator_console_auth_token"
            if not token.is_file():
                raise ScriptError("The emulator's console token is missing. Start the emulator once from Android Studio.")
            self.send("auth", token.read_text().strip(), label="signing in to the emulator's console")
        except BaseException:
            self._socket.close()
            raise
        return self

    def __exit__(self, *_):
        self._socket.close()

    def send(self, *words, label):
        """Send one command. The label is used in errors, so that the command itself is never shown."""
        line = " ".join(words)
        if "\n" in line or "\r" in line:
            raise ScriptError(f"Line breaks are not allowed: {label}")
        self._socket.sendall((line + "\n").encode("utf-8"))
        self._answer(label)

    def _answer(self, label="connecting to the emulator's console"):
        for line in self._lines:
            if line.startswith("OK"):
                return
            if line.startswith("KO"):
                raise ScriptError(f"Failed: {label}")
        raise ScriptError(f"The console closed: {label}")

def why_sms_is_off(device):
    """What stops the app from reading bank SMS, or None. Nothing is turned on here."""
    settings = read_app_file(device, SETTINGS) or b""
    # A saved "true" is the setting's name, then a 2-byte value holding a 1
    if SMS_SETTING + b"\x12\x02\x08\x01" not in settings:
        return "Reading bank SMS is off. Turn it on in the app's Settings."
    granted = run(device, ["dumpsys", "package", APP])
    if any(f"{permission}: granted=true" not in granted for permission in SMS_PERMISSIONS):
        return "The app isn't allowed to read SMS. Allow it in the emulator's app settings."
    return None

def wait_for_app(device):
    """Wait until the number of transactions read from SMS stops changing"""
    previous, unchanged = None, 0
    for _ in range(20):
        time.sleep(3)
        try:
            counts = read_counts(device)
        except (ScriptError, sqlite3.DatabaseError):
            continue  # The app was writing while the files were copied
        unchanged = unchanged + 1 if counts == previous else 0
        if unchanged == 2:
            return
        previous = counts

def send_sms(device, messages):
    print(f"\n📱 Sending {len(messages)} SMS...")
    start_app(device)
    time.sleep(5)
    with EmulatorConsole(device.serial) as console:
        for index, sms in enumerate(messages, 1):
            console.send("sms send", sms.sender, sms.message, label=f"SMS {index} from {sms.sender}")
            time.sleep(0.3)
            if index % 30 == 0:
                print(f"   {index} of {len(messages)}")
    print("   Waiting for the app to read them...")
    wait_for_app(device)

# =============== MAIN ===============

def parse_arguments():
    parser = argparse.ArgumentParser(description="Generate test data for the Spendly app on an emulator")
    parser.add_argument("--months", type=int, default=6, help="Number of months to generate (default: 6)")
    only = parser.add_mutually_exclusive_group()
    only.add_argument("--sms-only", action="store_true", help="Only send SMS, leave the database alone")
    only.add_argument("--db-only", action="store_true", help="Only write to the database, send no SMS")
    parser.add_argument("--dry-run", action="store_true", help="Generate data without touching an emulator")
    parser.add_argument("--output", type=str, help="Save the generated data to a JSON file")
    parser.add_argument("--end-date", type=str, help="Last date to use (YYYY-MM-DD, default: now)")
    parser.add_argument("--variation", type=float, default=0.3, help="How much spending varies by month (0.0-1.0, default: 0.3)")
    parser.add_argument("--serial", type=str, help="Emulator to use, such as emulator-5554 (default: the only one running)")
    args = parser.parse_args()
    if args.months < 1:
        parser.error("--months must be at least 1")
    if not 0.0 <= args.variation <= 1.0:
        parser.error("--variation must be between 0.0 and 1.0")
    try:
        args.end = (
            datetime.strptime(args.end_date, "%Y-%m-%d").replace(hour=23, minute=59, second=59)
            if args.end_date else datetime.now().replace(microsecond=0)
        )
    except ValueError:
        parser.error("--end-date must look like 2026-12-31")
    return args

def make_all(months, make_month):
    return [item for year, month in months for item in make_month(year, month)]

def export(path, args, months, messages, transactions):
    data = {
        "metadata": {
            "generated_at": datetime.now().isoformat(),
            "months": [f"{year}-{month:02d}" for year, month in months],
            "total_sms": len(messages),
            "total_db_transactions": len(transactions),
            "variation": args.variation,
            "days_per_month": DAYS_PER_MONTH,
        },
        "sms": [sms._asdict() for sms in messages],
        "db_transactions": transactions,
    }
    Path(path).write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"\n💾 Saved the generated data to {path}")

def main():
    args = parse_arguments()
    months = generate_month_list(args.months, args.end)
    print("🎯 SPENDLY TEST DATA GENERATOR")
    print(f"Period: {months[0][0]}-{months[0][1]:02d} to {args.end:%Y-%m-%d} ({len(months)} months)")

    def make_transactions(account_ids):
        return make_all(months, lambda year, month: generate_db_transactions(
            year, month, DB_PER_MONTH, account_ids, args.variation, args.end))

    messages = [] if args.db_only else make_all(months, lambda year, month: generate_sms_transactions(
        year, month, SMS_PER_MONTH, DAYS_PER_MONTH, args.variation, args.end))
    transactions = []

    if args.dry_run:
        if not args.sms_only:
            transactions = make_transactions({"MY_ACCOUNT": 1, "CREDIT_CARD": 2, "DEBIT_CARD": 3})
        print(f"\n🏃 Dry run: {len(messages)} SMS and {len(transactions)} database transactions generated. Nothing was sent.")
        if args.output:
            export(args.output, args, months, messages, transactions)
        return

    device = connect(args.serial)
    print(f"Emulator: {device.serial}")
    sms_problem = why_sms_is_off(device) if messages else None
    if sms_problem and args.sms_only:
        raise ScriptError(f"{sms_problem} No SMS were sent.")

    try:
        device.app_stop(APP)
        before = read_counts(device)
        if not args.sms_only:
            print("\n💾 Writing to the database...")
            transactions = write_to_database(device, make_transactions)
        if messages and not sms_problem:
            send_sms(device, messages)
        device.app_stop(APP)
        after = read_counts(device)
    finally:
        start_app(device)

    if args.output:
        export(args.output, args, months, [] if sms_problem else messages, transactions)
    report(before, after, transactions, messages, sms_problem)

def report(before, after, transactions, messages, sms_problem):
    print("\n📊 In the app's database now (before):")
    names = {
        "expenses_direct": "Expenses added directly", "income_direct": "Income added directly",
        "expenses_sms": "Expenses read from SMS", "income_sms": "Income read from SMS",
    }
    for key, name in names.items():
        print(f"   {name}: {after[key]} ({before[key]})")
    added = {key: after[key] - before[key] for key in after}
    print(f"   Written directly: {added['expenses_direct'] + added['income_direct']} of {len(transactions)}")
    if sms_problem:
        raise ScriptError(f"{sms_problem} No SMS were sent.")
    print(f"   Read from SMS: {added['expenses_sms'] + added['income_sms']} of {len(messages)} sent")
    if added["expenses_direct"] + added["income_direct"] != len(transactions):
        raise ScriptError("Not every transaction reached the database.")

if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8", errors="replace")
    try:
        main()
    except KeyboardInterrupt:
        sys.exit("\n⚠️  Stopped")
    except ScriptError as problem:
        sys.exit(f"\n❌ {problem}")
