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
-- Name: create_user_room(); Type: FUNCTION; Schema: chat; Owner: -
--

CREATE FUNCTION chat.create_user_room() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    new_room_id BIGINT;
BEGIN
    INSERT INTO rooms(name) VALUES (NEW.username || '的房间')
        RETURNING id INTO new_room_id;
    INSERT INTO room_members(room_id, user_id, role) VALUES (new_room_id, NEW.id, 'owner');
    RETURN NEW;
END;
$$;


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


--
-- Name: notify_room(); Type: FUNCTION; Schema: chat; Owner: -
--

CREATE FUNCTION chat.notify_room() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    PERFORM pg_notify('rooms', json_build_object(
        'operation', TG_OP,
        'room_id', NEW.id
    )::TEXT);
    RETURN NULL;
END;
$$;


--
-- Name: notify_room_join_request(); Type: FUNCTION; Schema: chat; Owner: -
--

CREATE FUNCTION chat.notify_room_join_request() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    request_row room_join_requests%ROWTYPE;
BEGIN
    IF TG_OP = 'DELETE' THEN
        request_row := OLD;
    ELSE
        request_row := NEW;
    END IF;

    PERFORM pg_notify('room_join_requests', json_build_object(
        'operation', TG_OP,
        'request_id', request_row.id,
        'request_room_id', request_row.room_id,
        'request_user_id', request_row.user_id
    )::TEXT);
    RETURN NULL;
END;
$$;


--
-- Name: notify_room_member(); Type: FUNCTION; Schema: chat; Owner: -
--

CREATE FUNCTION chat.notify_room_member() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    member_row room_members%ROWTYPE;
BEGIN
    IF TG_OP = 'DELETE' THEN
        member_row := OLD;
    ELSE
        member_row := NEW;
    END IF;

    PERFORM pg_notify('room_members', json_build_object(
        'operation', TG_OP,
        'room_id', member_row.room_id,
        'user_id', member_row.user_id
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
    room_id bigint DEFAULT 1 NOT NULL,
    msg_type text DEFAULT 'text'::text NOT NULL,
    extra jsonb
);
ALTER TABLE ONLY chat.messages ALTER COLUMN id SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN user_id SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN text SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN create_at SET (pg_attver=57069496);
ALTER TABLE ONLY chat.messages ALTER COLUMN room_id SET (pg_attver=57145344);
ALTER TABLE ONLY chat.messages ALTER COLUMN msg_type SET (pg_attver=57271264);
ALTER TABLE ONLY chat.messages ALTER COLUMN extra SET (pg_attver=57272544);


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
-- Name: passkey_challenges; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.passkey_challenges (
    challenge text NOT NULL,
    user_id bigint,
    expires_at timestamp with time zone DEFAULT (now() + '00:05:00'::interval) NOT NULL
);
ALTER TABLE ONLY chat.passkey_challenges ALTER COLUMN challenge SET (pg_attver=57304184);
ALTER TABLE ONLY chat.passkey_challenges ALTER COLUMN user_id SET (pg_attver=57304184);
ALTER TABLE ONLY chat.passkey_challenges ALTER COLUMN expires_at SET (pg_attver=57304184);


--
-- Name: passkey_credentials; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.passkey_credentials (
    credential_id text NOT NULL,
    user_id bigint NOT NULL,
    public_key_x text NOT NULL,
    public_key_y text NOT NULL,
    sign_count bigint DEFAULT 0 NOT NULL,
    label text DEFAULT ''::text NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    last_used_at timestamp with time zone
);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN credential_id SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN user_id SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN public_key_x SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN public_key_y SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN sign_count SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN label SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN create_at SET (pg_attver=57275776);
ALTER TABLE ONLY chat.passkey_credentials ALTER COLUMN last_used_at SET (pg_attver=57275776);


--
-- Name: room_join_requests; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.room_join_requests (
    id bigint NOT NULL,
    room_id bigint NOT NULL,
    user_id bigint NOT NULL,
    create_at timestamp with time zone DEFAULT now() NOT NULL
);
ALTER TABLE ONLY chat.room_join_requests ALTER COLUMN id SET (pg_attver=57220688);
ALTER TABLE ONLY chat.room_join_requests ALTER COLUMN room_id SET (pg_attver=57220688);
ALTER TABLE ONLY chat.room_join_requests ALTER COLUMN user_id SET (pg_attver=57220688);
ALTER TABLE ONLY chat.room_join_requests ALTER COLUMN create_at SET (pg_attver=57220688);


--
-- Name: room_join_requests_id_seq; Type: SEQUENCE; Schema: chat; Owner: -
--

CREATE SEQUENCE chat.room_join_requests_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: room_join_requests_id_seq; Type: SEQUENCE OWNED BY; Schema: chat; Owner: -
--

ALTER SEQUENCE chat.room_join_requests_id_seq OWNED BY chat.room_join_requests.id;


--
-- Name: room_members; Type: TABLE; Schema: chat; Owner: -
--

CREATE TABLE chat.room_members (
    room_id bigint NOT NULL,
    user_id bigint NOT NULL,
    role text DEFAULT 'member'::text NOT NULL,
    CONSTRAINT room_members_role_check CHECK ((role = ANY (ARRAY['owner'::text, 'member'::text])))
);
ALTER TABLE ONLY chat.room_members ALTER COLUMN room_id SET (pg_attver=57165968);
ALTER TABLE ONLY chat.room_members ALTER COLUMN user_id SET (pg_attver=57165968);
ALTER TABLE ONLY chat.room_members ALTER COLUMN role SET (pg_attver=57192344);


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
    create_at timestamp with time zone DEFAULT now() NOT NULL,
    nickname text NOT NULL
);
ALTER TABLE ONLY chat.users ALTER COLUMN id SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN username SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN password_hash SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN create_at SET (pg_attver=56974480);
ALTER TABLE ONLY chat.users ALTER COLUMN nickname SET (pg_attver=57270144);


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
-- Name: room_join_requests id; Type: DEFAULT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_join_requests ALTER COLUMN id SET DEFAULT nextval('chat.room_join_requests_id_seq'::regclass);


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
-- Name: passkey_challenges passkey_challenges_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.passkey_challenges
    ADD CONSTRAINT passkey_challenges_pkey PRIMARY KEY (challenge);


--
-- Name: passkey_credentials passkey_credentials_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.passkey_credentials
    ADD CONSTRAINT passkey_credentials_pkey PRIMARY KEY (credential_id);


--
-- Name: room_join_requests room_join_requests_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_join_requests
    ADD CONSTRAINT room_join_requests_pkey PRIMARY KEY (id);


--
-- Name: room_join_requests room_join_requests_room_id_user_id_key; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_join_requests
    ADD CONSTRAINT room_join_requests_room_id_user_id_key UNIQUE (room_id, user_id);


--
-- Name: room_members room_members_pkey; Type: CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_members
    ADD CONSTRAINT room_members_pkey PRIMARY KEY (room_id, user_id);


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
-- Name: passkey_challenges_expires_at_idx; Type: INDEX; Schema: chat; Owner: -
--

CREATE INDEX passkey_challenges_expires_at_idx ON chat.passkey_challenges USING btree (expires_at);


--
-- Name: passkey_credentials_user_id_idx; Type: INDEX; Schema: chat; Owner: -
--

CREATE INDEX passkey_credentials_user_id_idx ON chat.passkey_credentials USING btree (user_id);


--
-- Name: room_members_user_id_idx; Type: INDEX; Schema: chat; Owner: -
--

CREATE INDEX room_members_user_id_idx ON chat.room_members USING btree (user_id);


--
-- Name: messages messages_notify; Type: TRIGGER; Schema: chat; Owner: -
--

CREATE TRIGGER messages_notify AFTER INSERT OR DELETE OR UPDATE ON chat.messages FOR EACH ROW EXECUTE FUNCTION chat.notify_chat_message();


--
-- Name: room_join_requests room_join_requests_notify; Type: TRIGGER; Schema: chat; Owner: -
--

CREATE TRIGGER room_join_requests_notify AFTER INSERT OR DELETE ON chat.room_join_requests FOR EACH ROW EXECUTE FUNCTION chat.notify_room_join_request();


--
-- Name: room_members room_members_notify; Type: TRIGGER; Schema: chat; Owner: -
--

CREATE TRIGGER room_members_notify AFTER INSERT OR DELETE ON chat.room_members FOR EACH ROW EXECUTE FUNCTION chat.notify_room_member();


--
-- Name: rooms rooms_notify; Type: TRIGGER; Schema: chat; Owner: -
--

CREATE TRIGGER rooms_notify AFTER UPDATE OF name ON chat.rooms FOR EACH ROW EXECUTE FUNCTION chat.notify_room();


--
-- Name: users users_create_room; Type: TRIGGER; Schema: chat; Owner: -
--

CREATE TRIGGER users_create_room AFTER INSERT ON chat.users FOR EACH ROW EXECUTE FUNCTION chat.create_user_room();


--
-- Name: messages messages_room_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.messages
    ADD CONSTRAINT messages_room_id_fkey FOREIGN KEY (room_id) REFERENCES chat.rooms(id) ON DELETE CASCADE;


--
-- Name: messages messages_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.messages
    ADD CONSTRAINT messages_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- Name: passkey_challenges passkey_challenges_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.passkey_challenges
    ADD CONSTRAINT passkey_challenges_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- Name: passkey_credentials passkey_credentials_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.passkey_credentials
    ADD CONSTRAINT passkey_credentials_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- Name: room_join_requests room_join_requests_room_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_join_requests
    ADD CONSTRAINT room_join_requests_room_id_fkey FOREIGN KEY (room_id) REFERENCES chat.rooms(id) ON DELETE CASCADE;


--
-- Name: room_join_requests room_join_requests_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_join_requests
    ADD CONSTRAINT room_join_requests_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- Name: room_members room_members_room_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_members
    ADD CONSTRAINT room_members_room_id_fkey FOREIGN KEY (room_id) REFERENCES chat.rooms(id) ON DELETE CASCADE;


--
-- Name: room_members room_members_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.room_members
    ADD CONSTRAINT room_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- Name: sessions sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: chat; Owner: -
--

ALTER TABLE ONLY chat.sessions
    ADD CONSTRAINT sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES chat.users(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--


