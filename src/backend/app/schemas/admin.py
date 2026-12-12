from pydantic import BaseModel


class SignupPoint(BaseModel):
    date: str
    count: int


class UserStatsOut(BaseModel):
    total_users: int
    registered_users: int
    email_registered_users: int
    guest_users: int
    active_users_30d: int
    new_today: int
    new_last_7_days: int
    daily_signups: list[SignupPoint]
