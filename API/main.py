from fastapi import FastAPI, HTTPException, Depends
from pydantic import BaseModel
from sqlalchemy import create_engine, Column, Integer, String, Boolean, ForeignKey
from sqlalchemy.orm import declarative_base, sessionmaker, relationship, Session

DATABASE_URL = "postgresql://postgres:admin@localhost/visionary"

engine = create_engine(DATABASE_URL)
SessionLocal = sessionmaker(bind=engine)
Base = declarative_base()

# Database Models
class User(Base):
    __tablename__ = "users"

    id = Column(Integer, primary_key=True, index=True)
    name = Column(String, nullable=False)
    password = Column(String, nullable=False)
    age = Column(Integer)
    mac = Column(String)
    phone_number = Column(String)
    image = Column(String)

class Contact(Base):
    __tablename__ = "contacts"

    id = Column(Integer, primary_key=True, index=True)
    user_id = Column(Integer, ForeignKey("users.id"), nullable=False)
    name = Column(String, nullable=False)
    is_emergency = Column(Boolean, default=False)
    relationship = Column(String)
    image = Column(String)

class ContactPhoneNumber(Base):
    __tablename__ = "contact_phone_numbers"

    id = Column(Integer, primary_key=True, index=True)
    contact_id = Column(Integer, ForeignKey("contacts.id"), nullable=False)
    phone_number = Column(String, nullable=False)

# Pydantic Schemas
class UserCreate(BaseModel):
    name: str
    password: str
    age: int
    mac: str
    phone_number: str
    image: str

class UserResponse(BaseModel):
    id: int
    name: str
    age: int
    mac: str
    phone_number: str
    image: str

class ContactCreate(BaseModel):
    user_id: int
    name: str
    is_emergency: bool = False
    relationship: str
    image: str

class ContactResponse(BaseModel):
    id: int
    user_id: int
    name: str
    is_emergency: bool
    relationship: str
    image: str

class PhoneNumberCreate(BaseModel):
    contact_id: int
    phone_number: str

class PhoneNumberResponse(BaseModel):
    id: int
    contact_id: int
    phone_number: str

# FastAPI app
app = FastAPI()

# Dependency to get DB session
def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()

# User Routes
@app.post("/users/", response_model=UserResponse)
def create_user(user: UserCreate, db: Session = Depends(get_db)):
    db_user = User(**user.dict())
    db.add(db_user)
    db.commit()
    db.refresh(db_user)
    return db_user

@app.get("/users/{user_id}", response_model=UserResponse)
def get_user(user_id: int, db: Session = Depends(get_db)):
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(status_code=404, detail="User not found")
    return user

@app.put("/users/{user_id}", response_model=UserResponse)
def update_user(user_id: int, user: UserCreate, db: Session = Depends(get_db)):
    db_user = db.query(User).filter(User.id == user_id).first()
    if not db_user:
        raise HTTPException(status_code=404, detail="User not found")
    for key, value in user.dict().items():
        setattr(db_user, key, value)
    db.commit()
    db.refresh(db_user)
    return db_user

@app.delete("/users/{user_id}")
def delete_user(user_id: int, db: Session = Depends(get_db)):
    db_user = db.query(User).filter(User.id == user_id).first()
    if not db_user:
        raise HTTPException(status_code=404, detail="User not found")
    db.delete(db_user)
    db.commit()
    return {"message": "User deleted"}

# Contact Routes
@app.post("/contacts/", response_model=ContactResponse)
def create_contact(contact: ContactCreate, db: Session = Depends(get_db)):
    db_contact = Contact(**contact.dict())
    db.add(db_contact)
    db.commit()
    db.refresh(db_contact)
    return db_contact

@app.get("/contacts/{contact_id}", response_model=ContactResponse)
def get_contact(contact_id: int, db: Session = Depends(get_db)):
    contact = db.query(Contact).filter(Contact.id == contact_id).first()
    if not contact:
        raise HTTPException(status_code=404, detail="Contact not found")
    return contact

@app.put("/contacts/{contact_id}", response_model=ContactResponse)
def update_contact(contact_id: int, contact: ContactCreate, db: Session = Depends(get_db)):
    db_contact = db.query(Contact).filter(Contact.id == contact_id).first()
    if not db_contact:
        raise HTTPException(status_code=404, detail="Contact not found")
    for key, value in contact.dict().items():
        setattr(db_contact, key, value)
    db.commit()
    db.refresh(db_contact)
    return db_contact

@app.delete("/contacts/{contact_id}")
def delete_contact(contact_id: int, db: Session = Depends(get_db)):
    db_contact = db.query(Contact).filter(Contact.id == contact_id).first()
    if not db_contact:
        raise HTTPException(status_code=404, detail="Contact not found")
    db.delete(db_contact)
    db.commit()
    return {"message": "Contact deleted"}

# Phone Number Routes
@app.post("/phone_numbers/", response_model=PhoneNumberResponse)
def create_phone_number(phone_number: PhoneNumberCreate, db: Session = Depends(get_db)):
    db_phone = ContactPhoneNumber(**phone_number.dict())
    db.add(db_phone)
    db.commit()
    db.refresh(db_phone)
    return db_phone

@app.get("/phone_numbers/{phone_id}", response_model=PhoneNumberResponse)
def get_phone_number(phone_id: int, db: Session = Depends(get_db)):
    phone_number = db.query(ContactPhoneNumber).filter(ContactPhoneNumber.id == phone_id).first()
    if not phone_number:
        raise HTTPException(status_code=404, detail="Phone number not found")
    return phone_number

@app.put("/phone_numbers/{phone_id}", response_model=PhoneNumberResponse)
def update_phone_number(phone_id: int, phone_number: PhoneNumberCreate, db: Session = Depends(get_db)):
    db_phone = db.query(ContactPhoneNumber).filter(ContactPhoneNumber.id == phone_id).first()
    if not db_phone:
        raise HTTPException(status_code=404, detail="Phone number not found")
    for key, value in phone_number.dict().items():
        setattr(db_phone, key, value)
    db.commit()
    db.refresh(db_phone)
    return db_phone

@app.delete("/phone_numbers/{phone_id}")
def delete_phone_number(phone_id: int, db: Session = Depends(get_db)):
    db_phone = db.query(ContactPhoneNumber).filter(ContactPhoneNumber.id == phone_id).first()
    if not db_phone:
        raise HTTPException(status_code=404, detail="Phone number not found")
    db.delete(db_phone)
    db.commit()
    return {"message": "Phone number deleted"}

# Get all contacts for a user
@app.get("/contacts/user/{user_id}", response_model=list[ContactResponse])
def get_contacts_for_user(user_id: int, db: Session = Depends(get_db)):
    contacts = db.query(Contact).filter(Contact.user_id == user_id).all()
    return contacts

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="127.0.0.1", port=8001)