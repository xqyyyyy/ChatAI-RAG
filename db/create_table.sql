# -- 创建数据库
# CREATE DATABASE IF NOT EXISTS chat_ai
#     CHARACTER SET utf8mb4
#     COLLATE utf8mb4_general_ci;

-- 使用该数据库
USE chat_ai;
create table chat_messages
(
    id              bigint auto_increment
        primary key,
    conversation_id varchar(255)               not null,
    message_type    enum ('USER', 'ASSISTANT') not null,
    content         text                       not null,
    created_at      datetime                   not null
);

create index idx_conversation_id
    on chat_messages (conversation_id);

create table id_agent
(
    id         varchar(255)                           not null
        primary key,
    agent_type enum ('custom', 'spelling', 'rednote', 'knowledge') not null,
    created_at datetime                               not null
);

create table user
(
    id          bigint unsigned null,
    phone       varchar(11)     null,
    password    varchar(128)    null,
    nick_name   varchar(32)     null,
    icon        varchar(255)    null,
    create_time timestamp       null,
    update_time timestamp       null
);

-- 新增对话-文件关联表（多对多）
create table chat_message_files
(
    id bigint auto_increment primary key,
    conversation_id varchar(255) NOT NULL,
    chat_message_id bigint not null,
    file_url varchar(255) not null,
    file_name varchar(255) not null,
    constraint fk_chat_message_id foreign key (chat_message_id) references chat_messages(id) on delete cascade
);

create index idx_chat_message_id on chat_message_files (chat_message_id);

create index idx_conversation_id on chat_message_files (conversation_id);

-- 知识库文件表（已重命名为 knowledge）
CREATE TABLE knowledge (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    file_url VARCHAR(255) NOT NULL,
    file_size BIGINT,
    file_type VARCHAR(255),
    upload_time DATETIME NOT NULL,
    description VARCHAR(255)
);

CREATE TABLE knowledge_chunk (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    page_num INT,
    section VARCHAR(100),
    chunk_index INT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    embedding TEXT,
    FOREIGN KEY (file_id) REFERENCES knowledge(id) ON DELETE CASCADE
);

-- 产品参数表
CREATE TABLE product_params (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_id BIGINT NOT NULL,
    product_id VARCHAR(64),
    product_name VARCHAR(255),
    param_name VARCHAR(255) NOT NULL,
    param_value TEXT,
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (file_id) REFERENCES knowledge(id) ON DELETE CASCADE
);