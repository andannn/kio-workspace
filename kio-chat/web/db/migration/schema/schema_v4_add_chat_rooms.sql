--
-- PostgreSQL database dump
--


-- Dumped from database version 17.12 (Debian 17.12-1.pgdg13+1)
-- Dumped by pg_dump version 18.3

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: chat; Type: SCHEMA; Schema: -; Owner: -
--

CREATE SCHEMA chat;


--
-- Name: notify_chat_message(); Type: FUNCTION; Schema: chat; Owner: -
--

CREATE FUNCTION chat.notify_chat_message() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    message_row messages%ROWTYPE;
BEGIN
    IF TG_OP = 'DELETE' THEN
        message_row := OLD;
    ELSE
        message_row := NEW;
    END IF;

    PERFORM pg_notify('chat_messages', json_build_object(
        'operation', TG_OP,
        'message_id', message_row.id,
        'room_id', message_row.room_id
    )::TEXT);
    RETURN NULL;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: messages; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.messages (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    text text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    room_id bigint DEFAULT 1 NOT NULL
);
ALTER TABLE ONLY chat.messages ALTER COLUMN id SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN user_id SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN text SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN create_at SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN room_id SET (pg_attver=57145344);


--
-- Name: messages_id_seq; Type: SEQUENCE; Schema: chat; Owner: -
--

CREATE SEQUENCE chat.messages_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: messages_id_seq; Type: SEQUENCE OWNED BY; Schema: chat; Owner: -
--

ALTER SEQUENCE chat.messages_id_seq OWNED BY chat.messages.id;


--
-- Name: rooms; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.rooms (
    id bigint NOT NULL,
    name text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY chat.rooms ALTER COLUMN id SET (pg_attver=57131704);
ALTER TABLE ONLY chat.rooms ALTER COLUMN name SET (pg_attver=57131704);
ALTER TABLE ONLY chat.rooms ALTER COLUMN create_at SET (pg_attver=57131704);


--
-- Name: rooms_id_seq; Type: SEQUENCE; Schema: chat; Owner: -
--

CREATE SEQUENCE chat.rooms_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: rooms_id_seq; Type: SEQUENCE OWNED BY; Schema: chat; Owner: -
--

ALTER SEQUENCE chat.rooms_id_seq OWNED BY chat.rooms.id;


--
-- Name: sessions; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.sessions (
    id text NOT NULL,
    user_id bigint NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY chat.sessions ALTER COLUMN id SET (pg_attver=56992680);
ALTER TABLE ONLY chat.sessions ALTER COLUMN user_id SET (pg_attver=56992680);
ALTER TABLE ONLY chat.sessions ALTER COLUMN create_at SET (pg_attver=56992680);


--
-- Name: users; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.users (
    id bigint NOT NULL,
    username text NOT NULL,
    password_hash text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY chat.users ALTER COLUMN id SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN username SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN password_hash SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN create_at SET (pg_attver=56974480);


--
-- Name: users_id_seq; Type: SEQUENCE; Schema: chat; Owner: -
--

CREATE SEQUENCE chat.users_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: users_id_seq; Type: SEQUENCE OWNED BY; Schema: chat; Owner: -
--

ALTER SEQUENCE chat.users_id_seq OWNED BY chat.users.id;


--
-- Name: messages id; Type: DEFAULT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.messages ALTER COLUMN id SET DEFAULT nextval('chat.messages_id_seq'::regclass);


--
-- Name: rooms id; Type: DEFAULT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.rooms ALTER COLUMN id SET DEFAULT nextval('chat.rooms_id_seq'::regclass);


--
-- Name: users id; Type: DEFAULT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.users ALTER COLUMN id SET DEFAULT nextval('chat.users_id_seq'::regclass);


--
-- Name: messages messages_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.messages
    ADD CONSTRAINT messages_pkey PRIMARY KEY (id);


--
-- Name: rooms rooms_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.rooms
    ADD CONSTRAINT rooms_pkey PRIMARY KEY (id);


--
-- Name: sessions sessions_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.sessions
    ADD CONSTRAINT sessions_pkey PRIMARY KEY (id);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: users users_username_key; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.users
    ADD CONSTRAINT users_username_key UNIQUE (username);


--
-- Name: messages_room_id_id_idx; Type: INDEX; Schema: chat; Owner: -
--

CREATE INDEX messages_room_id_id_idx ON chat.messages USING btree (room_id, id);


--
-- Name: messages messages_notify; Type: TRIGGER; Schema: chat; Owner: -
--

CREATE TRIGGER messages_notify AFTER INSERT OR DELETE OR UPDATE ON chat.messages FOR EACH ROW EXECUTE FUNCTION chat.notify_chat_message();


--
-- Name: messages messages_room_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.messages
    ADD CONSTRAINT messages_room_id_fkey FOREIGN KEY (room_id) REFERENCES chat.rooms(id);


--
-- Name: messages messages_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.messages
    ADD CONSTRAINT messages_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- Name: sessions sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.sessions
    ADD CONSTRAINT sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--


