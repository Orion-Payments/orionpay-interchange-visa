-- Schema de teste: visa_interchange como está no banco local (pg_dump -s, sem o histórico do Flyway)
-- mais o pedaço de core/ops que o interchange lê (core.transaction e ops.settlement_entry, só as colunas usadas).
-- As migrations do interchange (db/migration) rodam por cima, como em produção.
--
-- PostgreSQL database dump
--


-- Dumped from database version 18.2
-- Dumped by pg_dump version 18.2


--
-- Name: visa_interchange; Type: SCHEMA; Schema: -; Owner: -
--

CREATE SCHEMA visa_interchange;




--
-- Name: audit_log_base; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.audit_log_base (
    correlation_uuid character varying(36) NOT NULL,
    raw_line_content character varying(170),
    processing_status_id integer,
    status_message text,
    created_at timestamp without time zone NOT NULL,
    updated_at timestamp without time zone
);


--
-- Name: batch_job_execution; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.batch_job_execution (
    job_execution_id bigint NOT NULL,
    version bigint,
    job_instance_id bigint NOT NULL,
    create_time timestamp without time zone NOT NULL,
    start_time timestamp without time zone,
    end_time timestamp without time zone,
    status character varying(10),
    exit_code character varying(2500),
    exit_message character varying(2500),
    last_updated timestamp without time zone
);


--
-- Name: batch_job_execution_context; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.batch_job_execution_context (
    job_execution_id bigint NOT NULL,
    short_context character varying(2500) NOT NULL,
    serialized_context text
);


--
-- Name: batch_job_execution_params; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.batch_job_execution_params (
    job_execution_id bigint NOT NULL,
    parameter_name character varying(100) NOT NULL,
    parameter_type character varying(100) NOT NULL,
    parameter_value character varying(2500),
    identifying character(1) NOT NULL
);


--
-- Name: batch_job_execution_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.batch_job_execution_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: batch_job_instance; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.batch_job_instance (
    job_instance_id bigint NOT NULL,
    version bigint,
    job_name character varying(100) NOT NULL,
    job_key character varying(32) NOT NULL
);


--
-- Name: batch_job_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.batch_job_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: batch_step_execution; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.batch_step_execution (
    step_execution_id bigint NOT NULL,
    version bigint NOT NULL,
    step_name character varying(100) NOT NULL,
    job_execution_id bigint NOT NULL,
    create_time timestamp without time zone NOT NULL,
    start_time timestamp without time zone,
    end_time timestamp without time zone,
    status character varying(10),
    commit_count bigint,
    read_count bigint,
    filter_count bigint,
    write_count bigint,
    read_skip_count bigint,
    write_skip_count bigint,
    process_skip_count bigint,
    rollback_count bigint,
    exit_code character varying(2500),
    exit_message character varying(2500),
    last_updated timestamp without time zone
);


--
-- Name: batch_step_execution_context; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.batch_step_execution_context (
    step_execution_id bigint NOT NULL,
    short_context character varying(2500) NOT NULL,
    serialized_context text
);


--
-- Name: batch_step_execution_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.batch_step_execution_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_administrative_fees; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_administrative_fees (
    id bigint NOT NULL,
    file_control_id bigint,
    fee_reason_code character varying(4),
    billing_amount numeric(19,2),
    billing_currency character varying(3),
    is_incentive boolean DEFAULT false,
    audit_uuid character varying(36)
);


--
-- Name: visa_administrative_fees_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_administrative_fees_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_administrative_fees_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_administrative_fees_id_seq OWNED BY visa_interchange.visa_administrative_fees.id;


--
-- Name: visa_audit_base; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_audit_base (
    uuid character varying(36) NOT NULL,
    raw_text_row character varying(170),
    processing_status_code integer,
    processing_description text,
    date_created timestamp without time zone NOT NULL,
    date_updated timestamp without time zone
);


--
-- Name: visa_clearing_presentation; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_clearing_presentation (
    id bigint NOT NULL,
    country_code character varying(3),
    settlement_type character varying(3),
    national_reimbursement_fee numeric(19,2),
    installment_count integer,
    transaction_type character varying(2),
    card_sequence_number character varying(3),
    terminal_verification_results character varying(10),
    cryptogram_amount numeric(19,2),
    issuer_application_data text
);


--
-- Name: visa_clearing_presentation_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_clearing_presentation_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_clearing_presentation_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_clearing_presentation_id_seq OWNED BY visa_interchange.visa_clearing_presentation.id;


--
-- Name: visa_currency_conversion; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_currency_conversion (
    id bigint NOT NULL,
    master_id bigint,
    original_currency_code character varying(3),
    original_amount numeric(19,4),
    conversion_rate numeric(19,7),
    conversion_date date,
    settlement_amount_brl numeric(19,2),
    markup_fee numeric(19,2) DEFAULT 0.00,
    audit_uuid character varying(36)
);


--
-- Name: visa_currency_conversion_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_currency_conversion_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_currency_conversion_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_currency_conversion_id_seq OWNED BY visa_interchange.visa_currency_conversion.id;


--
-- Name: visa_dispute_details_brazil; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_dispute_details_brazil (
    id bigint NOT NULL,
    master_id bigint,
    national_reimbursement_fee numeric(19,2),
    settlement_type character varying(3),
    country_code character varying(3) DEFAULT '076'::character varying,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP
);


--
-- Name: visa_dispute_details_brazil_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_dispute_details_brazil_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_dispute_details_brazil_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_dispute_details_brazil_id_seq OWNED BY visa_interchange.visa_dispute_details_brazil.id;


--
-- Name: visa_dispute_management; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_dispute_management (
    id bigint NOT NULL,
    return_reason_code_primary character varying(3),
    return_reason_code_secondary character varying(3),
    original_source_amount numeric(19,2),
    original_source_currency character varying(3),
    fee_program_indicator_submitted character varying(3),
    fee_program_indicator_assessed character varying(3),
    interchange_fee_amount numeric(19,2),
    interchange_fee_sign character varying(1)
);


--
-- Name: visa_dispute_management_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_dispute_management_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_dispute_management_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_dispute_management_id_seq OWNED BY visa_interchange.visa_dispute_management.id;


--
-- Name: visa_file_control; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_file_control (
    id bigint NOT NULL,
    audit_uuid character varying(36),
    file_name character varying(255),
    file_type_indicator character varying(10),
    source_bin character varying(6),
    transmission_date date,
    total_record_count integer,
    total_amount numeric(19,2),
    status_name character varying(20),
    control_movement_date date
);


--
-- Name: visa_file_control_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_file_control_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_file_control_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_file_control_id_seq OWNED BY visa_interchange.visa_file_control.id;


--
-- Name: visa_file_header; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_file_header (
    id bigint NOT NULL,
    audit_uuid character varying(36),
    file_type_code character varying(10),
    processing_bin character varying(6),
    transmission_date date,
    unique_file_id character varying(30),
    is_test_environment boolean,
    release_number character varying(3),
    security_code character varying(8)
);


--
-- Name: visa_file_header_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_file_header_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_file_header_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_file_header_id_seq OWNED BY visa_interchange.visa_file_header.id;


--
-- Name: visa_file_headers; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_file_headers (
    id bigint NOT NULL,
    audit_uuid character varying(36),
    file_type_label character varying(10),
    processing_bin character varying(6),
    transmission_date date,
    unique_file_id character varying(30),
    test_option_flag character varying(4),
    security_code character varying(8),
    delivery_code character varying(1),
    release_number character varying(3)
);


--
-- Name: visa_file_headers_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_file_headers_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_file_headers_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_file_headers_id_seq OWNED BY visa_interchange.visa_file_headers.id;


--
-- Name: visa_file_summary; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_file_summary (
    id bigint NOT NULL,
    header_id bigint,
    batch_number character varying(6),
    total_transactions_count integer,
    monetary_records_count integer,
    total_tcr_rows_count integer,
    total_aggregate_amount numeric(19,2),
    file_status_name character varying(20),
    movement_reference_date date
);


--
-- Name: visa_file_summary_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_file_summary_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_file_summary_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_file_summary_id_seq OWNED BY visa_interchange.visa_file_summary.id;


--
-- Name: visa_file_trailers; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_file_trailers (
    id bigint NOT NULL,
    file_header_id bigint,
    batch_number character varying(6),
    transaction_count integer,
    monetary_record_count integer,
    total_record_count integer,
    total_destination_amount numeric(19,2),
    hash_total_hexa character varying(4),
    status_name character varying(20),
    source_file_name character varying(255),
    movement_date date
);


--
-- Name: visa_file_trailers_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_file_trailers_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_file_trailers_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_file_trailers_id_seq OWNED BY visa_interchange.visa_file_trailers.id;


--
-- Name: visa_fraud_reports; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_fraud_reports (
    id bigint NOT NULL,
    master_id bigint,
    fraud_type_code character varying(2),
    fraud_investigation_status character varying(1),
    vic_code character varying(2),
    fraud_zone_code character varying(1),
    terminal_id character varying(8),
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    audit_uuid character varying(36)
);


--
-- Name: visa_fraud_reports_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_fraud_reports_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_fraud_reports_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_fraud_reports_id_seq OWNED BY visa_interchange.visa_fraud_reports.id;


--
-- Name: visa_national_reversal_details; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_national_reversal_details (
    id bigint NOT NULL,
    clearing_record_id bigint,
    national_reimbursement_fee numeric(19,2),
    settlement_type character varying(3),
    reason_code character varying(4),
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP
);


--
-- Name: visa_national_reversal_details_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_national_reversal_details_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_national_reversal_details_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_national_reversal_details_id_seq OWNED BY visa_interchange.visa_national_reversal_details.id;


--
-- Name: visa_reconciliation_history; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_reconciliation_history (
    id bigint NOT NULL,
    master_id bigint,
    old_status character varying(20),
    new_status character varying(20),
    changed_by character varying(50) DEFAULT 'SYSTEM_BATCH'::character varying,
    change_reason text,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    changed_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    reason text,
    settlement_master_id bigint
);


--
-- Name: visa_reconciliation_history_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_reconciliation_history_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_reconciliation_history_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_reconciliation_history_id_seq OWNED BY visa_interchange.visa_reconciliation_history.id;


--
-- Name: visa_settlement_acquirers; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_settlement_acquirers (
    id bigint NOT NULL,
    master_id bigint,
    acquiring_bin_primary character varying(6),
    card_acceptor_id_primary character varying(15),
    acquiring_bin_secondary character varying(6),
    card_acceptor_id_secondary character varying(15)
);


--
-- Name: visa_settlement_acquirers_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_settlement_acquirers_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_settlement_acquirers_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_settlement_acquirers_id_seq OWNED BY visa_interchange.visa_settlement_acquirers.id;


--
-- Name: visa_settlement_details; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_settlement_details (
    id bigint NOT NULL,
    master_settlement_id bigint,
    merchant_dba_name character varying(75),
    merchant_legal_name character varying(75),
    merchant_address_line1 character varying(60),
    merchant_address_line2 character varying(60),
    merchant_city character varying(29),
    mcc_primary character varying(4),
    mcc_secondary character varying(4),
    acquiring_bin_1 character varying(6),
    card_acceptor_id_1 character varying(15),
    acquiring_bin_2 character varying(6),
    card_acceptor_id_2 character varying(15)
);


--
-- Name: visa_settlement_details_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_settlement_details_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_settlement_details_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_settlement_details_id_seq OWNED BY visa_interchange.visa_settlement_details.id;


--
-- Name: visa_settlement_master; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_settlement_master (
    id bigint NOT NULL,
    file_control_id bigint,
    transaction_id_orionpay character varying(50) NOT NULL,
    card_bin character varying(8) NOT NULL,
    merchant_id_visa character varying(15),
    amount_gross numeric(19,2) NOT NULL,
    amount_interchange numeric(19,2),
    currency_code character varying(3) DEFAULT '986'::character varying,
    date_transaction date,
    settlement_date date,
    auth_code character varying(6),
    rrn_number character varying(12),
    audit_uuid character varying(36) NOT NULL,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    usage_code character varying(1),
    reason_code character varying(4),
    settlement_flag character varying(1),
    reconciliation_status character varying(20) DEFAULT 'PENDING'::character varying
);


--
-- Name: COLUMN visa_settlement_master.reconciliation_status; Type: COMMENT; Schema: visa_interchange; Owner: -
--

COMMENT ON COLUMN visa_interchange.visa_settlement_master.reconciliation_status IS 'Status do ciclo financeiro: PENDING (recebido da Visa), MATCHED (confirmado internamente), DISPUTED (em contestação), SETTLED (liquidado na conta)';


--
-- Name: visa_settlement_master_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_settlement_master_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_settlement_master_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_settlement_master_id_seq OWNED BY visa_interchange.visa_settlement_master.id;


--
-- Name: visa_vouchers; Type: TABLE; Schema: visa_interchange; Owner: -
--

CREATE TABLE visa_interchange.visa_vouchers (
    id bigint NOT NULL,
    master_id bigint,
    voucher_serial_number character varying(15),
    source_terminal_id character varying(8),
    entry_method character varying(2),
    raw_voucher_data text
);


--
-- Name: visa_vouchers_id_seq; Type: SEQUENCE; Schema: visa_interchange; Owner: -
--

CREATE SEQUENCE visa_interchange.visa_vouchers_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: visa_vouchers_id_seq; Type: SEQUENCE OWNED BY; Schema: visa_interchange; Owner: -
--

ALTER SEQUENCE visa_interchange.visa_vouchers_id_seq OWNED BY visa_interchange.visa_vouchers.id;


--
-- Name: visa_administrative_fees id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_administrative_fees ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_administrative_fees_id_seq'::regclass);


--
-- Name: visa_clearing_presentation id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_clearing_presentation ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_clearing_presentation_id_seq'::regclass);


--
-- Name: visa_currency_conversion id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_currency_conversion ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_currency_conversion_id_seq'::regclass);


--
-- Name: visa_dispute_details_brazil id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_dispute_details_brazil ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_dispute_details_brazil_id_seq'::regclass);


--
-- Name: visa_dispute_management id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_dispute_management ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_dispute_management_id_seq'::regclass);


--
-- Name: visa_file_control id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_control ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_file_control_id_seq'::regclass);


--
-- Name: visa_file_header id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_header ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_file_header_id_seq'::regclass);


--
-- Name: visa_file_headers id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_headers ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_file_headers_id_seq'::regclass);


--
-- Name: visa_file_summary id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_summary ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_file_summary_id_seq'::regclass);


--
-- Name: visa_file_trailers id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_trailers ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_file_trailers_id_seq'::regclass);


--
-- Name: visa_fraud_reports id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_fraud_reports ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_fraud_reports_id_seq'::regclass);


--
-- Name: visa_national_reversal_details id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_national_reversal_details ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_national_reversal_details_id_seq'::regclass);


--
-- Name: visa_reconciliation_history id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_reconciliation_history ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_reconciliation_history_id_seq'::regclass);


--
-- Name: visa_settlement_acquirers id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_acquirers ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_settlement_acquirers_id_seq'::regclass);


--
-- Name: visa_settlement_details id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_details ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_settlement_details_id_seq'::regclass);


--
-- Name: visa_settlement_master id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_master ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_settlement_master_id_seq'::regclass);


--
-- Name: visa_vouchers id; Type: DEFAULT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_vouchers ALTER COLUMN id SET DEFAULT nextval('visa_interchange.visa_vouchers_id_seq'::regclass);


--
-- Name: audit_log_base audit_log_base_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.audit_log_base
    ADD CONSTRAINT audit_log_base_pkey PRIMARY KEY (correlation_uuid);


--
-- Name: batch_job_execution_context batch_job_execution_context_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_execution_context
    ADD CONSTRAINT batch_job_execution_context_pkey PRIMARY KEY (job_execution_id);


--
-- Name: batch_job_execution batch_job_execution_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_execution
    ADD CONSTRAINT batch_job_execution_pkey PRIMARY KEY (job_execution_id);


--
-- Name: batch_job_instance batch_job_instance_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_instance
    ADD CONSTRAINT batch_job_instance_pkey PRIMARY KEY (job_instance_id);


--
-- Name: batch_step_execution_context batch_step_execution_context_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_step_execution_context
    ADD CONSTRAINT batch_step_execution_context_pkey PRIMARY KEY (step_execution_id);


--
-- Name: batch_step_execution batch_step_execution_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_step_execution
    ADD CONSTRAINT batch_step_execution_pkey PRIMARY KEY (step_execution_id);


--
-- Name: batch_job_instance job_inst_un; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_instance
    ADD CONSTRAINT job_inst_un UNIQUE (job_name, job_key);


--
-- Name: visa_administrative_fees visa_administrative_fees_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_administrative_fees
    ADD CONSTRAINT visa_administrative_fees_pkey PRIMARY KEY (id);


--
-- Name: visa_audit_base visa_audit_base_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_audit_base
    ADD CONSTRAINT visa_audit_base_pkey PRIMARY KEY (uuid);


--
-- Name: visa_clearing_presentation visa_clearing_presentation_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_clearing_presentation
    ADD CONSTRAINT visa_clearing_presentation_pkey PRIMARY KEY (id);


--
-- Name: visa_currency_conversion visa_currency_conversion_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_currency_conversion
    ADD CONSTRAINT visa_currency_conversion_pkey PRIMARY KEY (id);


--
-- Name: visa_dispute_details_brazil visa_dispute_details_brazil_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_dispute_details_brazil
    ADD CONSTRAINT visa_dispute_details_brazil_pkey PRIMARY KEY (id);


--
-- Name: visa_dispute_management visa_dispute_management_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_dispute_management
    ADD CONSTRAINT visa_dispute_management_pkey PRIMARY KEY (id);


--
-- Name: visa_file_control visa_file_control_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_control
    ADD CONSTRAINT visa_file_control_pkey PRIMARY KEY (id);


--
-- Name: visa_file_header visa_file_header_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_header
    ADD CONSTRAINT visa_file_header_pkey PRIMARY KEY (id);


--
-- Name: visa_file_headers visa_file_headers_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_headers
    ADD CONSTRAINT visa_file_headers_pkey PRIMARY KEY (id);


--
-- Name: visa_file_summary visa_file_summary_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_summary
    ADD CONSTRAINT visa_file_summary_pkey PRIMARY KEY (id);


--
-- Name: visa_file_trailers visa_file_trailers_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_trailers
    ADD CONSTRAINT visa_file_trailers_pkey PRIMARY KEY (id);


--
-- Name: visa_fraud_reports visa_fraud_reports_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_fraud_reports
    ADD CONSTRAINT visa_fraud_reports_pkey PRIMARY KEY (id);


--
-- Name: visa_national_reversal_details visa_national_reversal_details_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_national_reversal_details
    ADD CONSTRAINT visa_national_reversal_details_pkey PRIMARY KEY (id);


--
-- Name: visa_reconciliation_history visa_reconciliation_history_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_reconciliation_history
    ADD CONSTRAINT visa_reconciliation_history_pkey PRIMARY KEY (id);


--
-- Name: visa_settlement_acquirers visa_settlement_acquirers_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_acquirers
    ADD CONSTRAINT visa_settlement_acquirers_pkey PRIMARY KEY (id);


--
-- Name: visa_settlement_details visa_settlement_details_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_details
    ADD CONSTRAINT visa_settlement_details_pkey PRIMARY KEY (id);


--
-- Name: visa_settlement_master visa_settlement_master_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_master
    ADD CONSTRAINT visa_settlement_master_pkey PRIMARY KEY (id);


--
-- Name: visa_vouchers visa_vouchers_pkey; Type: CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_vouchers
    ADD CONSTRAINT visa_vouchers_pkey PRIMARY KEY (id);


--
-- Name: idx_visa_master_bin; Type: INDEX; Schema: visa_interchange; Owner: -
--

CREATE INDEX idx_visa_master_bin ON visa_interchange.visa_settlement_master USING btree (card_bin);


--
-- Name: idx_visa_master_date; Type: INDEX; Schema: visa_interchange; Owner: -
--

CREATE INDEX idx_visa_master_date ON visa_interchange.visa_settlement_master USING btree (settlement_date);


--
-- Name: idx_visa_reconciliation_pending; Type: INDEX; Schema: visa_interchange; Owner: -
--

CREATE INDEX idx_visa_reconciliation_pending ON visa_interchange.visa_settlement_master USING btree (reconciliation_status) WHERE ((reconciliation_status)::text = 'PENDING'::text);


--
-- Name: idx_visa_settlement_rrn; Type: INDEX; Schema: visa_interchange; Owner: -
--

CREATE INDEX idx_visa_settlement_rrn ON visa_interchange.visa_settlement_master USING btree (rrn_number);


--
-- Name: visa_reconciliation_history fk_history_settlement; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_reconciliation_history
    ADD CONSTRAINT fk_history_settlement FOREIGN KEY (settlement_master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- Name: batch_job_execution_context job_exec_ctx_fk; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_execution_context
    ADD CONSTRAINT job_exec_ctx_fk FOREIGN KEY (job_execution_id) REFERENCES visa_interchange.batch_job_execution(job_execution_id);


--
-- Name: batch_job_execution_params job_exec_params_fk; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_execution_params
    ADD CONSTRAINT job_exec_params_fk FOREIGN KEY (job_execution_id) REFERENCES visa_interchange.batch_job_execution(job_execution_id);


--
-- Name: batch_step_execution job_exec_step_fk; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_step_execution
    ADD CONSTRAINT job_exec_step_fk FOREIGN KEY (job_execution_id) REFERENCES visa_interchange.batch_job_execution(job_execution_id);


--
-- Name: batch_job_execution job_inst_exec_fk; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_job_execution
    ADD CONSTRAINT job_inst_exec_fk FOREIGN KEY (job_instance_id) REFERENCES visa_interchange.batch_job_instance(job_instance_id);


--
-- Name: batch_step_execution_context step_exec_ctx_fk; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.batch_step_execution_context
    ADD CONSTRAINT step_exec_ctx_fk FOREIGN KEY (step_execution_id) REFERENCES visa_interchange.batch_step_execution(step_execution_id);


--
-- Name: visa_administrative_fees visa_administrative_fees_audit_uuid_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_administrative_fees
    ADD CONSTRAINT visa_administrative_fees_audit_uuid_fkey FOREIGN KEY (audit_uuid) REFERENCES visa_interchange.audit_log_base(correlation_uuid);


--
-- Name: visa_administrative_fees visa_administrative_fees_file_control_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_administrative_fees
    ADD CONSTRAINT visa_administrative_fees_file_control_id_fkey FOREIGN KEY (file_control_id) REFERENCES visa_interchange.visa_file_control(id);


--
-- Name: visa_currency_conversion visa_currency_conversion_audit_uuid_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_currency_conversion
    ADD CONSTRAINT visa_currency_conversion_audit_uuid_fkey FOREIGN KEY (audit_uuid) REFERENCES visa_interchange.audit_log_base(correlation_uuid);


--
-- Name: visa_currency_conversion visa_currency_conversion_master_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_currency_conversion
    ADD CONSTRAINT visa_currency_conversion_master_id_fkey FOREIGN KEY (master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- Name: visa_dispute_details_brazil visa_dispute_details_brazil_master_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_dispute_details_brazil
    ADD CONSTRAINT visa_dispute_details_brazil_master_id_fkey FOREIGN KEY (master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- Name: visa_file_control visa_file_control_audit_uuid_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_control
    ADD CONSTRAINT visa_file_control_audit_uuid_fkey FOREIGN KEY (audit_uuid) REFERENCES visa_interchange.audit_log_base(correlation_uuid);


--
-- Name: visa_file_header visa_file_header_audit_uuid_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_header
    ADD CONSTRAINT visa_file_header_audit_uuid_fkey FOREIGN KEY (audit_uuid) REFERENCES visa_interchange.audit_log_base(correlation_uuid);


--
-- Name: visa_file_headers visa_file_headers_audit_uuid_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_headers
    ADD CONSTRAINT visa_file_headers_audit_uuid_fkey FOREIGN KEY (audit_uuid) REFERENCES visa_interchange.visa_audit_base(uuid);


--
-- Name: visa_file_summary visa_file_summary_header_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_summary
    ADD CONSTRAINT visa_file_summary_header_id_fkey FOREIGN KEY (header_id) REFERENCES visa_interchange.visa_file_header(id);


--
-- Name: visa_file_trailers visa_file_trailers_file_header_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_file_trailers
    ADD CONSTRAINT visa_file_trailers_file_header_id_fkey FOREIGN KEY (file_header_id) REFERENCES visa_interchange.visa_file_headers(id);


--
-- Name: visa_fraud_reports visa_fraud_reports_audit_uuid_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_fraud_reports
    ADD CONSTRAINT visa_fraud_reports_audit_uuid_fkey FOREIGN KEY (audit_uuid) REFERENCES visa_interchange.audit_log_base(correlation_uuid);


--
-- Name: visa_fraud_reports visa_fraud_reports_master_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_fraud_reports
    ADD CONSTRAINT visa_fraud_reports_master_id_fkey FOREIGN KEY (master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- Name: visa_reconciliation_history visa_reconciliation_history_master_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_reconciliation_history
    ADD CONSTRAINT visa_reconciliation_history_master_id_fkey FOREIGN KEY (master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- Name: visa_settlement_acquirers visa_settlement_acquirers_master_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_settlement_acquirers
    ADD CONSTRAINT visa_settlement_acquirers_master_id_fkey FOREIGN KEY (master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- Name: visa_vouchers visa_vouchers_master_id_fkey; Type: FK CONSTRAINT; Schema: visa_interchange; Owner: -
--

ALTER TABLE ONLY visa_interchange.visa_vouchers
    ADD CONSTRAINT visa_vouchers_master_id_fkey FOREIGN KEY (master_id) REFERENCES visa_interchange.visa_settlement_master(id);


--
-- PostgreSQL database dump complete
--



-- ---------------------------------------------------------------- core/ops (do merchant-service; só o que o interchange lê)
CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS ops;

CREATE TABLE core.transaction (
    id uuid PRIMARY KEY,
    amount numeric(19,2) NOT NULL,
    auth_code varchar(20),
    authorization_code varchar(50),
    rrn varchar(12),
    card_bin varchar(6),
    card_brand varchar(20),
    card_last_four varchar(4),
    product_type varchar(30) NOT NULL,
    status varchar(30) NOT NULL,
    merchant_id uuid NOT NULL,
    created_at timestamp NOT NULL,
    source_entry_mode varchar(20),
    source_terminal_sn varchar(50),
    terminal_serial_number varchar(255)
);

-- Estabelecimento (TC 05: nome, cidade, CEP e UF no TCR 0; CNPJ no TCR 1 e no TCR 2 BRA; layout em
-- gateway-visa/tools/base2/LAYOUT.md)
CREATE TABLE core.merchant (
    id uuid PRIMARY KEY,
    legal_name varchar(255),
    document varchar(20),
    mcc varchar(4)
);

CREATE TABLE core.merchant_address (
    id uuid PRIMARY KEY,
    merchant_id uuid,
    city varchar(255),
    state varchar(2),
    zip_code varchar(9),
    is_main_address boolean
);

CREATE TABLE ops.settlement_entry (
    id uuid PRIMARY KEY,
    transaction_id uuid,
    total_installments integer
);
