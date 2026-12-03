Munim AI – Voice-Note Khata

AI-Powered Digital Ledger for Shopkeepers

Munim AI is an intelligent digital khata (ledger) system that converts Hindi, Hinglish, and English voice notes or text messages into structured financial transactions.

It helps shopkeepers manage customer records, track udhari (credit), record payments, and maintain accurate digital financial records without manual bookkeeping.

Project Overview

Traditional shopkeepers often maintain customer transactions in physical notebooks. Munim AI aims to simplify this process using AI-powered voice recognition and automated transaction extraction.

A shopkeeper can send a voice note or text message, and the system will extract the customer name, transaction amount, and transaction type.

Ambiguous information will be sent for confirmation before being saved to the ledger.

Key Features

Voice-to-Text: Convert Hindi, Hinglish, and English voice notes into text.

AI Transaction Extraction: Extract customer names, amounts, and transaction types.

Digital Khata: Maintain customer-wise credit and payment records.

Duplicate Message Prevention: Prevent duplicate WhatsApp messages from creating multiple transactions.

Confirmation System: Ask the shopkeeper to confirm ambiguous names or amounts.

Transaction Reversal: Undo incorrect ledger entries with an auditable reversal record.

Contact Dashboard: View customer details and outstanding balances.

Audit Trail: Maintain transaction and confirmation history.

Technology Stack

Layer

Technology

Frontend

React.js

Frontend Build Tool

Vite

Backend

Java, Spring Boot

Database

MySQL

ORM

Spring Data JPA / Hibernate

Voice Transcription

Whisper (planned integration)

AI Processing

Structured LLM Output

API

REST API

Project Structure

munim-ai/
│
├── public/
│   ├── favicon.svg
│   └── icons.svg
│
├── src/
│   └── React frontend source code
│
├── application.properties
├── pom.xml
├── schema.sql.txt
├── package.json
├── package-lock.json
├── vite.config.js
├── eslint.config.js
├── index.html
├── .gitignore
│
└── README.md

Database Structure

Database Name: munim_ai

Database: MySQL

The project currently includes five main tables:

Table

Purpose

Contact

Stores customer names and phone numbers

InboundMessage

Stores incoming WhatsApp messages

Transcript

Stores converted voice-note text

PendingConfirmation

Stores transactions awaiting confirmation

LedgerEntry

Stores customer credit and payment transactions

Database Schema

The SQL schema is available in the project file:

schema.sql.txt

To create the database, execute the SQL schema using MySQL Workbench.

CREATE DATABASE munim_ai;
USE munim_ai;

The InboundMessage table uses a UNIQUE constraint on message_id to prevent duplicate message insertion.

Frontend Setup

Prerequisites

Node.js

npm

VS Code

Installation

Clone the repository:

git clone YOUR_GITHUB_REPOSITORY_URL

Navigate to the frontend project directory:

cd munim-ai-frontend

Install dependencies:

npm install

Start the development server:

npm run dev

Open the local development URL displayed in the terminal.

Backend Setup

The backend will be developed using Java Spring Boot.

Planned backend components:

Controllers

Services

Repositories

Entity Classes

DTOs

Configuration

MySQL connection configuration will be maintained in application.properties.
